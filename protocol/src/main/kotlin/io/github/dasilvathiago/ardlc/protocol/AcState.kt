package io.github.dasilvathiago.ardlc.protocol

/** Modo de operação. [code] vai no byte 6, bits 5-7. */
enum class Mode(val code: Int) { AUTO(0), COOL(1), DRY(2), HEAT(4), FAN(6) }

/** Velocidade do ventilador. [code] vai no byte 4, bits 5-7. */
enum class FanSpeed(val code: Int) { AUTO(5), LOW(3), MEDIUM(2), HIGH(1) }

/**
 * Estado completo que vai em cada quadro. O protocolo não tem comandos
 * isolados: todo envio carrega todos os campos.
 */
data class AcState(
    val power: Boolean = false,
    val mode: Mode = Mode.COOL,
    val temperature: Int = 18,
    val fan: FanSpeed = FanSpeed.AUTO,
    val swingVertical: Boolean = true,
    val swingHorizontal: Boolean = false,
    val turbo: Boolean = false,
    val quiet: Boolean = false,
    val clean: Boolean = false,
) {
    init {
        require(!(turbo && quiet)) { "Turbo e silencioso não podem estar ligados juntos" }
    }

    /** Ligar o turbo desliga o silencioso. */
    fun withTurbo(on: Boolean) = copy(turbo = on, quiet = quiet && !on)

    /** Ligar o silencioso desliga o turbo. */
    fun withQuiet(on: Boolean) = copy(quiet = on, turbo = turbo && !on)

    fun withTemperature(celsius: Int) =
        copy(temperature = celsius.coerceIn(ElectraAc.MIN_TEMP, ElectraAc.MAX_TEMP))
}
