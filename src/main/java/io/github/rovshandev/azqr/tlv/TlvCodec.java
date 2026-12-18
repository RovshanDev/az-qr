package io.github.rovshandev.azqr.tlv;

import io.github.rovshandev.azqr.AzqrException;

import java.util.ArrayList;
import java.util.List;

/**
 * Writes and reads a sequence of {@link Tlv} objects.
 * The same format is used at the top level and inside templates (26, 27, 62, 64).
 */
public final class TlvCodec {

    private TlvCodec() {
    }

    public static String encode(List<Tlv> fields) {
        StringBuilder out = new StringBuilder();
        for (Tlv field : fields) {
            out.append(field.encode());
        }
        return out.toString();
    }

    /**
     * Splits {@code text} into data objects.
     *
     * @throws AzqrException if the text ends in the middle of a field or a length is not a number
     */
    public static List<Tlv> decode(String text) {
        int[] chars = text.codePoints().toArray();
        List<Tlv> fields = new ArrayList<>();
        int i = 0;
        while (i < chars.length) {
            if (i + 4 > chars.length) {
                throw new AzqrException("Truncated field header at position " + i);
            }
            String id = new String(chars, i, 2);
            String lengthText = new String(chars, i + 2, 2);
            if (!lengthText.matches("\\d{2}")) {
                throw new AzqrException("Field " + id + " has a bad length: " + lengthText);
            }
            int length = Integer.parseInt(lengthText);
            int start = i + 4;
            if (start + length > chars.length) {
                throw new AzqrException("Field " + id + " says " + length + " characters, but the text ends earlier");
            }
            fields.add(new Tlv(id, new String(chars, start, length)));
            i = start + length;
        }
        return fields;
    }
}
