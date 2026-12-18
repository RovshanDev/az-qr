package io.github.rovshandev.azqr.tlv;

import io.github.rovshandev.azqr.AzqrException;

/**
 * One EMV data object: a two-digit ID, a two-digit length and the value.
 * Example: {@code new Tlv("53", "944")} is written as {@code 5303944}.
 *
 * <p>The length counts characters (Unicode code points), not bytes.
 */
public record Tlv(String id, String value) {

    public static final int MAX_LENGTH = 99;

    public Tlv {
        if (id == null || !id.matches("\\d{2}")) {
            throw new AzqrException("ID must be two digits: " + id);
        }
        if (value == null || value.isEmpty()) {
            throw new AzqrException("Field " + id + " has an empty value");
        }
        int length = value.codePointCount(0, value.length());
        if (length > MAX_LENGTH) {
            throw new AzqrException("Field " + id + " is longer than 99 characters: " + length);
        }
    }

    public int length() {
        return value.codePointCount(0, value.length());
    }

    /** ID + length (two digits) + value. */
    public String encode() {
        return id + String.format("%02d", length()) + value;
    }
}
