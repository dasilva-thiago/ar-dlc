package io.github.dasilvathiago.ardlc.protocol

import io.github.dasilvathiago.ardlc.legacy.LegacyElectraProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Trava o sinal que já funciona no ar real. Se algum destes testes falhar,
 * o app passou a mandar outra coisa: não "conserte" o valor esperado.
 */
class SignalLockTest {

    /** COOL, 18 °C, vento auto, swing vertical ligado. */
    private val coolSwing18 = AcState(
        mode = Mode.COOL, temperature = 18, fan = FanSpeed.AUTO,
        swingVertical = true, swingHorizontal = false,
    )

    @Test fun ligado_confirmadoNoAr() {
        assertEquals(
            "C3 50 E0 00 A0 00 20 00 00 20 00 08 DB",
            ElectraAc.toHex(ElectraAc.encode(coolSwing18.copy(power = true))),
        )
    }

    @Test fun desligado_calculado() {
        assertEquals(
            "C3 50 E0 00 A0 00 20 00 00 00 00 08 BB",
            ElectraAc.toHex(ElectraAc.encode(coolSwing18.copy(power = false))),
        )
    }

    @Test fun tempos_doQuadroLigado() {
        val bytes = ElectraAc.encode(coolSwing18.copy(power = true))
        val p = ElectraAc.toPattern(bytes)

        assertEquals(38_000, ElectraAc.FREQUENCY_HZ)
        assertEquals(212, p.size)
        assertEquals(9166, p[0])
        assertEquals(4470, p[1])
        // Cada bit: marca de 646 µs e espaço de 1647 (bit 1) ou 547 (bit 0), LSB primeiro.
        for (i in bytes.indices) {
            for (bit in 0 until 8) {
                val k = 2 + (i * 8 + bit) * 2
                assertEquals(646, p[k])
                val one = (bytes[i].toInt() shr bit) and 1 == 1
                assertEquals("byte $i bit $bit", if (one) 1647 else 547, p[k + 1])
            }
        }
        assertEquals(646, p[210])
        assertEquals(20000, p[211])
        assertEquals(180_354, p.sum())
    }

    @Test fun tempos_inicioDoPrimeiroByte() {
        // 0xC3 = 1100 0011, LSB primeiro: 1 1 0 0 0 0 1 1
        val p = ElectraAc.toPattern(ElectraAc.encode(coolSwing18.copy(power = true)))
        val spaces = (0 until 8).map { p[3 + it * 2] }
        assertEquals(listOf(1647, 1647, 547, 547, 547, 547, 1647, 1647), spaces)
    }

    /**
     * Compara com o ElectraProtocol.java original em todas as combinações que
     * ele aceitava (inclusive temperaturas fora da faixa e os dois códigos de tecla).
     */
    @Test fun igualAoOriginal_emTodoOEspacoAntigo() {
        val fans = listOf(FanSpeed.AUTO, FanSpeed.LOW, FanSpeed.MEDIUM, FanSpeed.HIGH)
        var count = 0
        for (power in listOf(false, true)) for (t in 14..32) for (fan in fans)
            for (sv in listOf(false, true)) for (sh in listOf(false, true))
                for (key in listOf(ElectraAc.BYTE11_NORMAL, ElectraAc.BYTE11_ALT)) {
                    val legacy = LegacyElectraProtocol.cool(power, t, fan.code, sv, sh, key)
                    val state = AcState(power, Mode.COOL, t, fan, sv, sh)
                    val now = ElectraAc.encode(state, key)
                    val label = "power=$power t=$t fan=$fan sv=$sv sh=$sh key=$key"
                    assertArrayEquals(label, legacy, now)
                    assertArrayEquals(label, LegacyElectraProtocol.toPattern(legacy), ElectraAc.toPattern(now))
                    count++
                }
        assertEquals(1216, count)
    }

    @Test fun constantesIguaisAoOriginal() {
        assertEquals(LegacyElectraProtocol.FREQ_HZ, ElectraAc.FREQUENCY_HZ)
        assertEquals(LegacyElectraProtocol.MIN_TEMP, ElectraAc.MIN_TEMP)
        assertEquals(LegacyElectraProtocol.MAX_TEMP, ElectraAc.MAX_TEMP)
        assertEquals(LegacyElectraProtocol.KEY_DEFAULT, ElectraAc.BYTE11_NORMAL)
        assertEquals(LegacyElectraProtocol.KEY_ALT, ElectraAc.BYTE11_ALT)
    }

    @Test fun hex_igualAoOriginal() {
        val input = "c3 50 e0 00 a0 00 20 00 00 20 00 08 00"
        assertArrayEquals(LegacyElectraProtocol.fromHex(input), ElectraAc.fromHex(input))
        assertEquals("C3 50 E0 00 A0 00 20 00 00 20 00 08 DB", ElectraAc.toHex(ElectraAc.fromHex(input)))
        assertEquals(
            "C3 50 E0 00 A0 00 20 00 00 20 00 08 DB",
            ElectraAc.toHex(ElectraAc.fromHex("C350E000A0002000002000 08")),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun hex_invalido() {
        ElectraAc.fromHex("C3 50 ZZ")
    }
}
