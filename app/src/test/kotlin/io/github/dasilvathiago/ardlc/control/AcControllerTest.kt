package io.github.dasilvathiago.ardlc.control

import io.github.dasilvathiago.ardlc.protocol.AcState
import io.github.dasilvathiago.ardlc.protocol.ElectraAc
import io.github.dasilvathiago.ardlc.protocol.FanSpeed
import io.github.dasilvathiago.ardlc.protocol.Mode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AcControllerTest {

    private class FakeIr(var available: Boolean = true) : IrTransmitter {
        val sent = mutableListOf<IntArray>()
        var failNext = false
        override val isAvailable get() = available
        override fun transmit(frequencyHz: Int, pattern: IntArray) {
            assertEquals(38_000, frequencyHz)
            if (failNext) {
                failNext = false
                throw IllegalStateException("emissor ocupado")
            }
            sent += pattern
        }

        /** Decodifica os padrões enviados de volta para hex, para comparar com facilidade. */
        fun hex(): List<String> = sent.map { p ->
            val bytes = ByteArray(ElectraAc.LENGTH) { i ->
                var v = 0
                for (bit in 0 until 8) if (p[2 + (i * 8 + bit) * 2 + 1] == ElectraAc.ONE_SPACE) v = v or (1 shl bit)
                v.toByte()
            }
            ElectraAc.toHex(bytes)
        }
    }

    private class MemoryStore(var stored: Stored = Stored()) : StateStore {
        var saves = 0
        override fun load() = stored
        override fun save(stored: Stored) {
            this.stored = stored
            saves++
        }
    }

    private val on18 = "C3 50 E0 00 A0 00 20 00 00 20 00 08 DB"
    private val off18 = "C3 50 E0 00 A0 00 20 00 00 00 00 08 BB"

    /** A fila roda no backgroundScope, que advanceUntilIdle() ignora: avança o relógio virtual. */
    private fun TestScope.settle() {
        testScheduler.advanceTimeBy(10_000)
        testScheduler.runCurrent()
    }

    private fun TestScope.controller(ir: FakeIr, store: MemoryStore = MemoryStore()) = AcController(
        transmitter = ir,
        store = store,
        scope = backgroundScope,
        irDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test fun gelarComSwing_umUnicoComandoComOsBytesConfirmados() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(swingVertical = false, mode = Mode.DRY))))
        c.coolWithSwing()
        settle()
        assertEquals(listOf(on18), ir.hex())
        assertEquals(AcState(power = true), c.state.value.lastSent)
    }

    @Test fun desligar_enviaBytesCalculados() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(power = true))))
        c.turnOff()
        settle()
        assertEquals(listOf(off18), ir.hex())
    }

    @Test fun arDesligado_ajustesSoSalvam() = runTest {
        val ir = FakeIr()
        val store = MemoryStore()
        val c = controller(ir, store)
        c.changeTemperature(+2)
        c.setFan(FanSpeed.HIGH)
        c.setMode(Mode.DRY)
        c.setSwingVertical(false)
        c.setTurbo(true)
        c.setClean(true)
        settle()
        assertTrue(ir.sent.isEmpty())
        assertFalse(c.state.value.sending)
        val saved = store.stored.state
        assertEquals(20, saved.temperature)
        assertEquals(FanSpeed.HIGH, saved.fan)
        assertEquals(Mode.DRY, saved.mode)
        assertFalse(saved.power)
        assertTrue(saved.turbo && saved.clean && !saved.swingVertical)
    }

    @Test fun arDesligado_ligarEnviaOsAjustesSalvos() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        c.changeTemperature(+1)
        c.turnOn()
        settle()
        val expected = ElectraAc.toHex(ElectraAc.encode(AcState(power = true, temperature = 19)))
        assertEquals(listOf(expected), ir.hex())
    }

    @Test fun arDesligado_luzNaoEnvia() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        assertFalse(c.toggleLight())
        settle()
        assertTrue(ir.sent.isEmpty())
    }

    @Test fun arLigado_ajusteEnvia() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(power = true))))
        c.changeTemperature(-1)
        settle()
        assertEquals(listOf(ElectraAc.toHex(ElectraAc.encode(AcState(power = true, temperature = 17)))), ir.hex())
        assertEquals(17, c.state.value.lastSent?.temperature)
    }

    @Test fun falha_naoMostraNovoEstadoComoAplicado() = runTest {
        val ir = FakeIr()
        val store = MemoryStore(Stored(AcState(power = true), lastSent = AcState(power = true)))
        val c = controller(ir, store)
        val errors = mutableListOf<String>()
        backgroundScope.launchCollect(c, errors)

        ir.failNext = true
        c.changeTemperature(+3)
        assertEquals(21, c.state.value.desired.temperature) // aparece como pedido, enquanto envia
        assertTrue(c.state.value.sending)
        settle()

        val ui = c.state.value
        assertEquals(18, ui.desired.temperature)
        assertEquals(18, ui.lastSent?.temperature)
        assertFalse(ui.lastSend!!.ok)
        assertFalse(ui.sending)
        assertEquals(18, store.stored.state.temperature)
        assertEquals(1, errors.size)
        assertTrue(errors[0].contains("emissor ocupado"))
    }

    @Test fun semInfravermelho_avisaENaoAplica() = runTest {
        val ir = FakeIr(available = false)
        val c = controller(ir)
        c.coolWithSwing()
        settle()
        assertTrue(ir.sent.isEmpty())
        assertFalse(c.state.value.desired.power)
        assertNull(c.state.value.lastSent)
        assertEquals(AcController.NO_IR, c.state.value.lastSend?.error)
    }

    @Test fun toquesRapidos_viramUmComandoComOValorFinal() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(power = true))))
        repeat(5) { c.changeTemperature(+1) }
        settle()
        assertEquals(1, ir.sent.size)
        assertEquals(23, c.state.value.lastSent?.temperature)
    }

    @Test fun toquesDuranteEnvio_mandamOEstadoMaisRecenteDepois() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(power = true))))
        c.changeTemperature(+1)
        testScheduler.runCurrent() // primeiro envio começa
        c.changeTemperature(+1)
        c.changeTemperature(+1)
        settle()
        assertTrue(ir.sent.size <= 2)
        assertEquals(21, c.state.value.lastSent?.temperature)
        assertEquals(21, (ir.hex().last().split(" ")[1].toInt(16) shr 3) + 8)
    }

    @Test fun botoesPrincipais_sempreEnviamMesmoSemMudanca() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        c.coolWithSwing(); settle()
        c.coolWithSwing(); settle()
        c.turnOff(); settle()
        c.turnOff(); settle()
        assertEquals(listOf(on18, on18, off18, off18), ir.hex())
    }

    @Test fun luz_soNoEnvioDoToque() = runTest {
        val ir = FakeIr()
        val c = controller(ir, MemoryStore(Stored(AcState(power = true))))
        assertTrue(c.toggleLight()); settle()
        c.changeTemperature(+1); settle()
        val hex = ir.hex()
        assertEquals("15", hex[0].split(" ")[11])
        assertEquals("08", hex[1].split(" ")[11])
    }

    @Test fun turboDesligaSilencioso() = runTest {
        val c = controller(FakeIr())
        c.setQuiet(true)
        c.setTurbo(true)
        assertTrue(c.state.value.desired.turbo)
        assertFalse(c.state.value.desired.quiet)
        c.setQuiet(true)
        assertFalse(c.state.value.desired.turbo)
    }

    @Test fun modoVentilar_travaTemperatura() = runTest {
        val c = controller(FakeIr())
        c.setMode(Mode.FAN)
        c.changeTemperature(+1)
        assertEquals(18, c.state.value.desired.temperature)
    }

    @Test fun quente_soComOpcaoMarcada() = runTest {
        val c = controller(FakeIr())
        c.setMode(Mode.HEAT)
        assertEquals(Mode.COOL, c.state.value.desired.mode)
        c.setHeatEnabled(true)
        c.setMode(Mode.HEAT)
        assertEquals(Mode.HEAT, c.state.value.desired.mode)
    }

    @Test fun temperatura_limites16e30() = runTest {
        val c = controller(FakeIr())
        repeat(20) { c.changeTemperature(+1) }
        assertEquals(30, c.state.value.desired.temperature)
        repeat(20) { c.changeTemperature(-1) }
        assertEquals(16, c.state.value.desired.temperature)
    }

    @Test fun varianteD_doisQuadrosComPausa() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        c.sendVariant(AcController.TestVariant.D_ON_THEN_SWING)
        testScheduler.runCurrent()
        assertEquals(1, ir.sent.size)
        testScheduler.advanceTimeBy(1_199); testScheduler.runCurrent()
        assertEquals(1, ir.sent.size)
        settle()
        assertEquals(listOf("C3 57 E0 00 A0 00 20 00 00 20 00 08 E2", on18), ir.hex())
    }

    @Test fun varianteB_eC() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        c.sendVariant(AcController.TestVariant.C_ALT_KEY); settle()
        c.sendVariant(AcController.TestVariant.B_BOTH_SWINGS); settle()
        assertEquals(
            listOf("C3 50 E0 00 A0 00 20 00 00 20 00 05 D8", "C3 50 00 00 A0 00 20 00 00 20 00 08 FB"),
            ir.hex(),
        )
    }

    @Test fun hexCru_naoMudaEstado() = runTest {
        val ir = FakeIr()
        val c = controller(ir)
        assertNull(c.sendRawHex(on18))
        settle()
        assertEquals(listOf(on18), ir.hex())
        assertFalse(c.state.value.desired.power)
        assertNull(c.state.value.lastSent)
        assertEquals("Digite 12 ou 13 bytes em hex", c.sendRawHex("xyz"))
    }

    @Test fun estadoSalvo_sobreviveARecriacao() = runTest {
        val store = MemoryStore()
        val c1 = controller(FakeIr(), store)
        c1.setHeatEnabled(true)
        c1.coolWithSwing(); settle()
        c1.setGuidedTestDone(true)
        val c2 = controller(FakeIr(), store)
        val ui = c2.state.value
        assertTrue(ui.desired.power)
        assertEquals(AcState(power = true), ui.lastSent)
        assertTrue(ui.settings.heatEnabled)
        assertTrue(ui.settings.guidedTestDone)
    }

    private fun CoroutineScope.launchCollect(c: AcController, into: MutableList<String>) =
        launch(Dispatchers.Unconfined) { c.errors.collect { into += it } }
}
