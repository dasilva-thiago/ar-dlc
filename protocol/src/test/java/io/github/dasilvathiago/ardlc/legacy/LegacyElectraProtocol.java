package io.github.dasilvathiago.ardlc.legacy;

// COPIA CONGELADA do ElectraProtocol.java original (v1, sinal confirmado no ar).
// Usada so como oraculo nos testes. Nao edite.
/**
 * Protocolo Electra/AUX (controles YKR-*), 13 bytes, LSB primeiro, 38 kHz.
 * Layout baseado em IRremoteESP8266 (ir_Electra.h / ir_Electra.cpp, LGPL-2.1).
 * Cada quadro leva o estado inteiro: modo, temperatura, ventilacao e swing.
 */
public final class LegacyElectraProtocol {
    public static final int FREQ_HZ = 38000;
    public static final int LENGTH = 13;
    public static final int FAN_AUTO = 5, FAN_LOW = 3, FAN_MED = 2, FAN_HIGH = 1;
    public static final int MODE_COOL = 1;
    public static final int MIN_TEMP = 16, MAX_TEMP = 30;
    public static final int KEY_DEFAULT = 0x08, KEY_ALT = 0x05;

    private static final int HDR_MARK = 9166, HDR_SPACE = 4470, BIT_MARK = 646;
    private static final int ONE_SPACE = 1647, ZERO_SPACE = 547, TAIL_SPACE = 20000;

    private LegacyElectraProtocol() {}

    public static byte[] cool(boolean power, int temp, int fan,
                              boolean swingV, boolean swingH, int key) {
        int t = Math.max(MIN_TEMP, Math.min(MAX_TEMP, temp));
        byte[] b = new byte[LENGTH];
        b[0] = (byte) 0xC3;
        b[1] = (byte) (((t - 8) << 3) | (swingV ? 0 : 7)); // 000 = swing ligado
        b[2] = (byte) ((swingH ? 0 : 7) << 5);
        b[4] = (byte) (fan << 5);
        b[6] = (byte) (MODE_COOL << 5);
        b[9] = (byte) (power ? 0x20 : 0x00);
        b[11] = (byte) key;
        fixChecksum(b);
        return b;
    }

    public static void fixChecksum(byte[] b) {
        int sum = 0;
        for (int i = 0; i < LENGTH - 1; i++) sum += b[i] & 0xFF;
        b[LENGTH - 1] = (byte) sum;
    }

    /** Tempos em microssegundos, alternando LED ligado/desligado. */
    public static int[] toPattern(byte[] b) {
        int[] p = new int[2 + b.length * 16 + 2];
        int n = 0;
        p[n++] = HDR_MARK;
        p[n++] = HDR_SPACE;
        for (byte v : b) {
            for (int bit = 0; bit < 8; bit++) {
                p[n++] = BIT_MARK;
                p[n++] = ((v >> bit) & 1) == 1 ? ONE_SPACE : ZERO_SPACE;
            }
        }
        p[n++] = BIT_MARK;
        p[n] = TAIL_SPACE;
        return p;
    }

    public static String toHex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte v : b) {
            if (s.length() > 0) s.append(' ');
            s.append(String.format("%02X", v & 0xFF));
        }
        return s.toString();
    }

    /** Aceita 12 ou 13 bytes em hex; o checksum e sempre recalculado. */
    public static byte[] fromHex(String text) {
        String h = text.replaceAll("\\s+", "");
        if (!h.matches("[0-9A-Fa-f]+") || (h.length() != 24 && h.length() != 26))
            throw new IllegalArgumentException("Digite 12 ou 13 bytes em hex");
        byte[] b = new byte[LENGTH];
        for (int i = 0; i < LENGTH - 1; i++)
            b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        fixChecksum(b);
        return b;
    }
}
