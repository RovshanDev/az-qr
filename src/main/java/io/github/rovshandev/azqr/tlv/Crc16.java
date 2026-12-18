package io.github.rovshandev.azqr.tlv;

import java.nio.charset.StandardCharsets;

/**
 * CRC-16 used by EMV QR (ISO/IEC 13239, polynomial 0x1021, initial value 0xFFFF).
 * Also known as CRC-16/CCITT-FALSE. The check value for "123456789" is 29B1.
 */
public final class Crc16 {

    private static final int POLYNOMIAL = 0x1021;
    private static final int INITIAL = 0xFFFF;

    private Crc16() {
    }

    /** Returns the checksum of the UTF-8 bytes of {@code text} as four upper-case hex digits. */
    public static String of(String text) {
        int crc = INITIAL;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ POLYNOMIAL : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
