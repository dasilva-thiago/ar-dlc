package io.github.dasilvathiago.ardlc.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Funções novas (experimentais até serem testadas no ar). Os valores seguem
 * ir_Electra.h da IRremoteESP8266. Bytes e bits contados a partir de 0.
 */
class NewFunctionsTest {
    private val base = AcState(power = true)

    private fun byteOf(state: AcState, index: Int, byte11: Int = ElectraAc.BYTE11_NORMAL) =
        ElectraAc.encode(state, byte11)[index].toInt() and 0xFF

    private fun checksumOk(b: ByteArray) {
        val sum = (0 until 12).sumOf { b[it].toInt() and 0xFF } and 0xFF
        assertEquals(sum, b[12].toInt() and 0xFF)
    }

    @Test fun modo_byte6_bits5a7() {
        assertEquals(0 shl 5, byteOf(base.copy(mode = Mode.AUTO), 6))
        assertEquals(1 shl 5, byteOf(base.copy(mode = Mode.COOL), 6))
        assertEquals(2 shl 5, byteOf(base.copy(mode = Mode.DRY), 6))
        assertEquals(4 shl 5, byteOf(base.copy(mode = Mode.HEAT), 6))
        assertEquals(6 shl 5, byteOf(base.copy(mode = Mode.FAN), 6))
    }

    @Test fun velocidade_byte4_bits5a7() {
        assertEquals(5 shl 5, byteOf(base.copy(fan = FanSpeed.AUTO), 4))
        assertEquals(3 shl 5, byteOf(base.copy(fan = FanSpeed.LOW), 4))
        assertEquals(2 shl 5, byteOf(base.copy(fan = FanSpeed.MEDIUM), 4))
        assertEquals(1 shl 5, byteOf(base.copy(fan = FanSpeed.HIGH), 4))
    }

    @Test fun swingVertical_byte1_bits0a2() {
        assertEquals(0, byteOf(base.copy(swingVertical = true), 1) and 0x07)
        assertEquals(7, byteOf(base.copy(swingVertical = false), 1) and 0x07)
    }

    @Test fun swingHorizontal_byte2_bits5a7() {
        assertEquals(0x00, byteOf(base.copy(swingHorizontal = true), 2))
        assertEquals(0xE0, byteOf(base.copy(swingHorizontal = false), 2))
    }

    @Test fun turbo_byte5_bit6_silencioso_bit7() {
        assertEquals(0x40, byteOf(base.copy(turbo = true), 5))
        assertEquals(0x80, byteOf(base.copy(quiet = true), 5))
        assertEquals(0x00, byteOf(base, 5))
    }

    @Test fun turboDesligaSilencioso_eViceVersa() {
        val quiet = base.withQuiet(true)
        val turbo = quiet.withTurbo(true)
        assertTrue(turbo.turbo)
        assertFalse(turbo.quiet)
        val back = turbo.withQuiet(true)
        assertTrue(back.quiet)
        assertFalse(back.turbo)
        // Desligar um não liga o outro.
        assertFalse(back.withQuiet(false).turbo)
    }

    @Test(expected = IllegalArgumentException::class)
    fun turboESilenciosoJuntos_proibido() {
        AcState(turbo = true, quiet = true)
    }

    @Test fun limpeza_byte9_bit2() {
        assertEquals(0x24, byteOf(base.copy(clean = true), 9))
        assertEquals(0x04, byteOf(base.copy(power = false, clean = true), 9))
        assertEquals(0x20, byteOf(base, 9))
    }

    @Test fun luzDoPainel_byte11() {
        assertEquals(0x15, ElectraAc.encodeLightToggle(base)[11].toInt() and 0xFF)
        assertEquals(0x08, ElectraAc.encode(base)[11].toInt() and 0xFF)
        checksumOk(ElectraAc.encodeLightToggle(base))
    }

    @Test fun temperatura_16a30() {
        for (t in 16..30) assertEquals(t - 8, byteOf(base.copy(temperature = t), 1) shr 3)
        assertEquals(16 - 8, byteOf(base.copy(temperature = 5), 1) shr 3)
        assertEquals(30 - 8, byteOf(base.copy(temperature = 32), 1) shr 3)
        assertEquals(30, base.withTemperature(31).temperature)
        assertEquals(16, base.withTemperature(15).temperature)
    }

    @Test fun checksum_emTodasAsCombinacoes() {
        for (mode in Mode.entries) for (fan in FanSpeed.entries) for (t in 16..30)
            for (flags in 0 until 32) {
                val s = AcState(
                    power = flags and 1 != 0, mode = mode, temperature = t, fan = fan,
                    swingVertical = flags and 2 != 0, swingHorizontal = flags and 4 != 0,
                    turbo = flags and 8 != 0, clean = flags and 16 != 0,
                )
                checksumOk(ElectraAc.encode(s))
                checksumOk(ElectraAc.encodeLightToggle(s))
            }
    }

    @Test fun bytesSemUso_ficamZerados() {
        val all = AcState(
            power = true, mode = Mode.HEAT, temperature = 30, fan = FanSpeed.LOW,
            swingVertical = false, swingHorizontal = false, turbo = true, clean = true,
        )
        val b = ElectraAc.encode(all)
        for (i in listOf(3, 7, 8, 10)) assertEquals("byte $i", 0, b[i].toInt())
        assertEquals(0xC3, b[0].toInt() and 0xFF)
    }
}

/** Mesmos bytes da tabela em docs/checklist-teste-no-ar.md. */
class ChecklistBytesTest {
    private val on = AcState(power = true)
    private fun hex(s: AcState, byte11: Int = ElectraAc.BYTE11_NORMAL) = ElectraAc.toHex(ElectraAc.encode(s, byte11))

    @Test fun tabelaDoChecklist() {
        assertEquals("C3 50 E0 00 A0 00 00 00 00 20 00 08 BB", hex(on.copy(mode = Mode.AUTO)))
        assertEquals("C3 50 E0 00 A0 00 40 00 00 20 00 08 FB", hex(on.copy(mode = Mode.DRY)))
        assertEquals("C3 50 E0 00 A0 00 C0 00 00 20 00 08 7B", hex(on.copy(mode = Mode.FAN)))
        assertEquals("C3 50 E0 00 A0 00 80 00 00 20 00 08 3B", hex(on.copy(mode = Mode.HEAT)))
        assertEquals("C3 50 E0 00 60 00 20 00 00 20 00 08 9B", hex(on.copy(fan = FanSpeed.LOW)))
        assertEquals("C3 50 E0 00 40 00 20 00 00 20 00 08 7B", hex(on.copy(fan = FanSpeed.MEDIUM)))
        assertEquals("C3 50 E0 00 20 00 20 00 00 20 00 08 5B", hex(on.copy(fan = FanSpeed.HIGH)))
        assertEquals("C3 50 00 00 A0 00 20 00 00 20 00 08 FB", hex(on.copy(swingHorizontal = true)))
        assertEquals("C3 50 E0 00 A0 40 20 00 00 20 00 08 1B", hex(on.withTurbo(true)))
        assertEquals("C3 50 E0 00 A0 80 20 00 00 20 00 08 5B", hex(on.withQuiet(true)))
        assertEquals("C3 50 E0 00 A0 00 20 00 00 24 00 08 DF", hex(on.copy(clean = true)))
        assertEquals("C3 50 E0 00 A0 00 20 00 00 20 00 15 E8", hex(on, ElectraAc.BYTE11_LIGHT_TOGGLE))
    }
}
