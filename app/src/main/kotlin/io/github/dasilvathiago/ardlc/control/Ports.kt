package io.github.dasilvathiago.ardlc.control

import io.github.dasilvathiago.ardlc.protocol.AcState

/** Emissor infravermelho. Implementado com ConsumerIrManager no app e com um fake nos testes. */
interface IrTransmitter {
    val isAvailable: Boolean

    /** Bloqueia até o sinal terminar. Lança exceção se falhar. */
    fun transmit(frequencyHz: Int, pattern: IntArray)
}

data class Settings(
    /** Mostra o modo Quente. O HJFI18C2WC é só frio, então começa desligado. */
    val heatEnabled: Boolean = false,
    val guidedTestDone: Boolean = false,
)

data class Stored(
    /** Ajustes atuais: o último comando que deu certo, mais o que foi mudado com o ar desligado. */
    val state: AcState = AcState(),
    /** Último comando que saiu pelo emissor sem erro. */
    val lastSent: AcState? = null,
    val settings: Settings = Settings(),
)

interface StateStore {
    fun load(): Stored
    fun save(stored: Stored)
}
