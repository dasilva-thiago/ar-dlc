package io.github.dasilvathiago.ardlc.protocol

/**
 * Protocolo Electra/AUX (controles YKR-*): 13 bytes, cada byte enviado do bit
 * menos significativo para o mais significativo, portadora de 38 kHz.
 *
 * Implementação própria. O mapa de bits segue a documentação de
 * IRremoteESP8266 (src/ir_Electra.h e ir_Electra.cpp, LGPL-2.1,
 * https://github.com/crankyoldgit/IRremoteESP8266). Nenhum código da
 * biblioteca foi copiado.
 *
 * Bytes e bits contados a partir de 0, bit 0 = menos significativo:
 * - byte 0: 0xC3 fixo
 * - byte 1: bits 3-7 temperatura - 8, bits 0-2 swing vertical (0 ligado, 7 parado)
 * - byte 2: bits 5-7 swing horizontal (0 ligado, 7 parado)
 * - byte 4: bits 5-7 velocidade
 * - byte 5: bit 6 turbo, bit 7 silencioso
 * - byte 6: bits 5-7 modo
 * - byte 9: bit 5 ligado, bit 2 limpeza
 * - byte 11: 0x08 normal, 0x15 quando a luz do painel é alternada
 * - byte 12: soma dos bytes 0-11 (8 bits)
 */
object ElectraAc {
    const val FREQUENCY_HZ = 38_000
    const val LENGTH = 13
    const val MIN_TEMP = 16
    const val MAX_TEMP = 30

    const val BYTE11_NORMAL = 0x08
    const val BYTE11_LIGHT_TOGGLE = 0x15

    /** Outro valor de "desligado" visto na biblioteca. Só para a variante C da área de testes. */
    const val BYTE11_ALT = 0x05

    // Tempos em microssegundos.
    const val HEADER_MARK = 9166
    const val HEADER_SPACE = 4470
    const val BIT_MARK = 646
    const val ONE_SPACE = 1647
    const val ZERO_SPACE = 547
    const val TAIL_SPACE = 20000

    private const val SWING_ON = 0
    private const val SWING_OFF = 7
    private const val TEMP_OFFSET = 8

    fun encode(state: AcState, byte11: Int = BYTE11_NORMAL): ByteArray {
        val temp = state.temperature.coerceIn(MIN_TEMP, MAX_TEMP)
        val b = ByteArray(LENGTH)
        b[0] = 0xC3.toByte()
        b[1] = (((temp - TEMP_OFFSET) shl 3) or swing(state.swingVertical)).toByte()
        b[2] = (swing(state.swingHorizontal) shl 5).toByte()
        b[4] = (state.fan.code shl 5).toByte()
        b[5] = (bit(state.turbo, 6) or bit(state.quiet, 7)).toByte()
        b[6] = (state.mode.code shl 5).toByte()
        b[9] = (bit(state.power, 5) or bit(state.clean, 2)).toByte()
        b[11] = byte11.toByte()
        fixChecksum(b)
        return b
    }

    /** Mesmo estado, com o byte 11 que alterna a luz do painel. Use só no envio do toque. */
    fun encodeLightToggle(state: AcState): ByteArray = encode(state, BYTE11_LIGHT_TOGGLE)

    fun fixChecksum(b: ByteArray) {
        require(b.size == LENGTH) { "O quadro tem $LENGTH bytes" }
        var sum = 0
        for (i in 0 until LENGTH - 1) sum += b[i].toInt() and 0xFF
        b[LENGTH - 1] = sum.toByte()
    }

    /** Tempos em microssegundos, alternando LED aceso e apagado, como pede o ConsumerIrManager. */
    fun toPattern(b: ByteArray): IntArray {
        val p = IntArray(2 + b.size * 16 + 2)
        var n = 0
        p[n++] = HEADER_MARK
        p[n++] = HEADER_SPACE
        for (v in b) {
            for (bit in 0 until 8) {
                p[n++] = BIT_MARK
                p[n++] = if ((v.toInt() shr bit) and 1 == 1) ONE_SPACE else ZERO_SPACE
            }
        }
        p[n++] = BIT_MARK
        p[n] = TAIL_SPACE
        return p
    }

    fun toHex(b: ByteArray): String = b.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    /** Aceita 12 ou 13 bytes em hex. O checksum é sempre recalculado. */
    fun fromHex(text: String): ByteArray {
        val h = text.filterNot { it.isWhitespace() }
        require(h.matches(Regex("[0-9A-Fa-f]+")) && (h.length == 24 || h.length == 26)) {
            "Digite 12 ou 13 bytes em hex"
        }
        val b = ByteArray(LENGTH)
        for (i in 0 until LENGTH - 1) b[i] = h.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        fixChecksum(b)
        return b
    }

    private fun swing(on: Boolean) = if (on) SWING_ON else SWING_OFF
    private fun bit(on: Boolean, position: Int) = if (on) 1 shl position else 0
}
