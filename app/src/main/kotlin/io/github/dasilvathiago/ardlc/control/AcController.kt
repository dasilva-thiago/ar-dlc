package io.github.dasilvathiago.ardlc.control

import io.github.dasilvathiago.ardlc.protocol.AcState
import io.github.dasilvathiago.ardlc.protocol.ElectraAc
import io.github.dasilvathiago.ardlc.protocol.FanSpeed
import io.github.dasilvathiago.ardlc.protocol.Mode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Regras do controle, sem nada de Android.
 *
 * Threads: chame os métodos públicos só no thread principal (o [scope] deve
 * rodar nele). Todo o estado é lido e escrito ali; só o envio infravermelho
 * vai para o [irDispatcher], um thread único, então dois sinais nunca se
 * sobrepõem.
 *
 * Toques rápidos: cada ajuste muda [UiState.desired] na hora e pede um envio.
 * A fila manda sempre o estado mais recente, então cinco toques em "+" viram
 * um ou dois comandos, nunca cinco.
 *
 * Falha: se o envio falhar, os ajustes voltam ao último estado confirmado e o
 * erro sai em [errors]. O novo estado nunca aparece como aplicado.
 *
 * Ar desligado: ajustes são só salvos. Só [turnOn] e [coolWithSwing] ligam.
 */
class AcController(
    private val transmitter: IrTransmitter,
    private val store: StateStore,
    private val scope: CoroutineScope,
    private val irDispatcher: CoroutineDispatcher,
    private val framePauseMs: Long = 1200,
) {
    data class LastSend(val seq: Long, val hex: List<String>, val error: String?, val isTest: Boolean) {
        val ok get() = error == null
    }

    data class UiState(
        /** O que os controles mostram: o último pedido do usuário. */
        val desired: AcState,
        /** Último comando que saiu sem erro. Não é o estado real do ar. */
        val lastSent: AcState?,
        val sending: Boolean,
        val lastSend: LastSend?,
        val irAvailable: Boolean,
        val settings: Settings,
    )

    enum class TestVariant { B_BOTH_SWINGS, C_ALT_KEY, D_ON_THEN_SWING }

    private sealed interface Job {
        data object Sync : Job
        class Frames(val frames: List<ByteArray>, val result: AcState?) : Job
    }

    private var committed: AcState
    private var desired: AcState
    private var lastSent: AcState?
    private var settings: Settings
    private var sending = false
    private var lastSend: LastSend? = null
    private var seq = 0L
    private var requested = 0L
    private var handled = 0L
    private var queued = 0
    private var lightPending = false

    private val jobs = Channel<Job>(Channel.UNLIMITED)
    private val _state: MutableStateFlow<UiState>
    val state: StateFlow<UiState>
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    val irAvailable: Boolean get() = transmitter.isAvailable

    init {
        val stored = store.load()
        committed = stored.state
        desired = stored.state
        lastSent = stored.lastSent
        settings = stored.settings
        _state = MutableStateFlow(snapshot())
        state = _state.asStateFlow()
        scope.launch { for (job in jobs) process(job) }
    }

    // Comandos que sempre transmitem, mesmo que nada tenha mudado na tela:
    // o app não sabe o estado real do ar.
    fun turnOn() = command { it.copy(power = true) }
    fun turnOff() = command { it.copy(power = false) }
    fun coolWithSwing() = command { it.copy(power = true, mode = Mode.COOL, swingVertical = true) }

    // Ajustes: transmitem só com o ar ligado.
    fun changeTemperature(delta: Int) =
        adjust { if (it.mode == Mode.FAN) it else it.withTemperature(it.temperature + delta) }

    fun setMode(mode: Mode) =
        adjust { if (mode == Mode.HEAT && !settings.heatEnabled) it else it.copy(mode = mode) }

    fun setFan(fan: FanSpeed) = adjust { it.copy(fan = fan) }
    fun setSwingVertical(on: Boolean) = adjust { it.copy(swingVertical = on) }
    fun setSwingHorizontal(on: Boolean) = adjust { it.copy(swingHorizontal = on) }
    fun setTurbo(on: Boolean) = adjust { it.withTurbo(on) }
    fun setQuiet(on: Boolean) = adjust { it.withQuiet(on) }
    fun setClean(on: Boolean) = adjust { it.copy(clean = on) }

    /** Alterna a luz do painel (byte 11 = 0x15 só neste envio). Só com o ar ligado. */
    fun toggleLight(): Boolean {
        if (!desired.power) return false
        lightPending = true
        requestSync()
        return true
    }

    fun setHeatEnabled(on: Boolean) {
        settings = settings.copy(heatEnabled = on)
        persist()
        publish()
    }

    fun setGuidedTestDone(done: Boolean) {
        settings = settings.copy(guidedTestDone = done)
        persist()
        publish()
    }

    /** Área de testes: "Gelar com swing" nas variantes B, C ou D. */
    fun sendVariant(variant: TestVariant) {
        val cool = desired.copy(power = true, mode = Mode.COOL, swingVertical = true)
        val target = if (variant == TestVariant.B_BOTH_SWINGS) cool.copy(swingHorizontal = true) else cool
        val frames = when (variant) {
            TestVariant.B_BOTH_SWINGS -> listOf(ElectraAc.encode(target))
            TestVariant.C_ALT_KEY -> listOf(ElectraAc.encode(target, ElectraAc.BYTE11_ALT))
            TestVariant.D_ON_THEN_SWING ->
                listOf(ElectraAc.encode(target.copy(swingVertical = false)), ElectraAc.encode(target))
        }
        enqueue(Job.Frames(frames, target))
    }

    /** Área de testes: envia bytes crus. Não muda o estado mostrado. Retorna o erro, se houver. */
    fun sendRawHex(text: String): String? = try {
        enqueue(Job.Frames(listOf(ElectraAc.fromHex(text)), null))
        null
    } catch (e: IllegalArgumentException) {
        e.message
    }

    private fun command(change: (AcState) -> AcState) {
        desired = change(desired)
        requestSync()
    }

    private fun adjust(change: (AcState) -> AcState) {
        val next = change(desired)
        if (next == desired) return
        desired = next
        when {
            desired.power -> requestSync()
            queued == 0 -> { committed = desired; persist(); publish() }
            // Um comando de desligar está saindo: ele leva este ajuste (ver commit).
            else -> publish()
        }
    }

    private fun requestSync() {
        requested++
        enqueue(Job.Sync)
    }

    private fun enqueue(job: Job) {
        queued++
        jobs.trySend(job)
        publish()
    }

    private suspend fun process(job: Job) {
        try {
            when (job) {
                Job.Sync -> {
                    if (handled == requested && !lightPending) return // já saiu num envio anterior
                    handled = requested
                    val target = desired
                    val light = lightPending
                    lightPending = false
                    val frame = if (light) ElectraAc.encodeLightToggle(target) else ElectraAc.encode(target)
                    if (transmit(listOf(frame), isTest = false)) commit(target) else revert()
                }
                is Job.Frames -> {
                    val result = job.result
                    if (transmit(job.frames, isTest = true) && result != null) {
                        desired = result
                        commit(result)
                    }
                }
            }
        } finally {
            queued--
            publish()
        }
    }

    private fun commit(target: AcState) {
        committed = target
        lastSent = target
        // Ajustes feitos com o ar desligado enquanto o comando saía.
        if (!desired.power && handled == requested) committed = desired
        persist()
    }

    private fun revert() {
        handled = requested // descarta pedidos que já estavam na fila
        lightPending = false
        desired = committed
    }

    private suspend fun transmit(frames: List<ByteArray>, isTest: Boolean): Boolean {
        sending = true
        publish()
        val error = if (!transmitter.isAvailable) {
            NO_IR
        } else {
            try {
                withContext(irDispatcher) {
                    frames.forEachIndexed { i, frame ->
                        if (i > 0) delay(framePauseMs)
                        transmitter.transmit(ElectraAc.FREQUENCY_HZ, ElectraAc.toPattern(frame))
                    }
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Falha ao enviar: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        sending = false
        lastSend = LastSend(++seq, frames.map(ElectraAc::toHex), error, isTest)
        if (error != null) _errors.tryEmit(error)
        return error == null
    }

    private fun persist() = store.save(Stored(committed, lastSent, settings))

    private fun publish() {
        _state.value = snapshot()
    }

    private fun snapshot() = UiState(
        desired = desired,
        lastSent = lastSent,
        sending = sending || queued > 0,
        lastSend = lastSend,
        irAvailable = transmitter.isAvailable,
        settings = settings,
    )

    companion object {
        const val NO_IR = "Este celular não tem emissor infravermelho."
    }
}
