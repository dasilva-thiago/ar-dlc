package io.github.dasilvathiago.ardlc.ui

import io.github.dasilvathiago.ardlc.protocol.AcState
import io.github.dasilvathiago.ardlc.protocol.FanSpeed
import io.github.dasilvathiago.ardlc.protocol.Mode

fun Mode.label() = when (this) {
    Mode.AUTO -> "Automático"
    Mode.COOL -> "Frio"
    Mode.DRY -> "Seco"
    Mode.HEAT -> "Quente"
    Mode.FAN -> "Ventilar"
}

fun FanSpeed.label() = when (this) {
    FanSpeed.AUTO -> "Auto"
    FanSpeed.LOW -> "Baixa"
    FanSpeed.MEDIUM -> "Média"
    FanSpeed.HIGH -> "Alta"
}

/** Funções que já estavam no app e funcionam no ar. O resto é experimental. */
fun Mode.isExperimental() = this != Mode.COOL
fun FanSpeed.isExperimental() = this != FanSpeed.AUTO

/** Resumo de um comando, para ler na tela e no TalkBack. */
fun AcState.summary(): String {
    if (!power) return "Desligado"
    val parts = mutableListOf("Ligado", mode.label())
    if (mode != Mode.FAN) parts += "$temperature °C"
    parts += "vento ${fan.label().lowercase()}"
    if (swingVertical) parts += "swing"
    if (swingHorizontal) parts += "swing horizontal"
    if (turbo) parts += "turbo"
    if (quiet) parts += "silencioso"
    if (clean) parts += "limpeza"
    return parts.joinToString(" · ")
}
