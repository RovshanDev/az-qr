package io.github.rovshandev.azqr;

import io.github.rovshandev.azqr.tlv.Crc16;
import io.github.rovshandev.azqr.tlv.Tlv;
import io.github.rovshandev.azqr.tlv.TlvCodec;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entry point of the library.
 *
 * <pre>{@code
 * String payload = Azqr.dynamicCode()
 *         .merchantId("123456789")
 *         .mcc("5812")
 *         .merchantName("Kafe Lezzet")
 *         .merchantCity("Baku")
 *         .amount(new BigDecimal("12.40"))
 *         .referenceNumber("ORD-1042")
 *         .build()
 *         .toPayload();
 *
 * AzqrCode code = Azqr.parse(payload);
 * }</pre>
 */
public final class Azqr {

    private Azqr() {
    }

    /** A code printed once, for example a sticker at the cash desk. The payer usually types the amount. */
    public static AzqrBuilder staticCode() {
        return new AzqrBuilder(PointOfInitiation.STATIC);
    }

    /** A code made for one payment, usually with the amount and an order reference. */
    public static AzqrBuilder dynamicCode() {
        return new AzqrBuilder(PointOfInitiation.DYNAMIC);
    }

    /**
     * Reads the text of an AZQR code, checks the CRC and every field.
     *
     * @throws AzqrException if the text is not a valid AZQR code
     */
    public static AzqrCode parse(String payload) {
        if (payload == null || !payload.startsWith("000201")) {
            throw new AzqrException("An AZQR code must start with 000201 (payload format 01)");
        }
        if (payload.length() < 8 || !payload.substring(payload.length() - 8, payload.length() - 4).equals("6304")) {
            throw new AzqrException("An AZQR code must end with the CRC field 63");
        }
        String expectedCrc = Crc16.of(payload.substring(0, payload.length() - 4));
        String actualCrc = payload.substring(payload.length() - 4).toUpperCase();
        if (!expectedCrc.equals(actualCrc)) {
            throw new AzqrException("CRC does not match: expected " + expectedCrc + ", found " + actualCrc);
        }

        Map<String, String> top = toMap(TlvCodec.decode(payload), "top level");
        Map<String, String> basic = toMap(TlvCodec.decode(required(top, "26")), "template 26");
        Map<String, String> merchant = toMap(TlvCodec.decode(required(top, "27")), "template 27");

        AzqrCode.AdditionalData additional = null;
        if (top.containsKey("62")) {
            Map<String, String> data = toMap(TlvCodec.decode(top.get("62")), "template 62");
            additional = new AzqrCode.AdditionalData(data.get("01"), data.get("05"), data.get("07"), data.get("08"));
        }
        AzqrCode.AlternateLanguage alternate = null;
        if (top.containsKey("64")) {
            Map<String, String> data = toMap(TlvCodec.decode(top.get("64")), "template 64");
            alternate = new AzqrCode.AlternateLanguage(data.get("00"), data.get("01"), data.get("02"));
        }

        List<Tlv> extras = new ArrayList<>();
        top.forEach((id, value) -> {
            if (AzqrCode.isExtraFieldId(id)) {
                extras.add(new Tlv(id, value));
            }
        });

        return new AzqrCode(
                PointOfInitiation.fromCode(required(top, "01")),
                basic.get("03"),
                TerminalType.fromCode(required(basic, "04")),
                time(basic.get("06"), "26/06"),
                time(basic.get("07"), "26/07"),
                MerchantIdType.fromCode(required(merchant, "00")),
                required(merchant, "01"),
                merchant.get("02"),
                required(top, "52"),
                required(top, "53"),
                amount(top.get("54")),
                required(top, "58"),
                required(top, "59"),
                required(top, "60"),
                top.get("61"),
                additional,
                alternate,
                extras);
    }

    private static Map<String, String> toMap(List<Tlv> fields, String where) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Tlv field : fields) {
            if (map.putIfAbsent(field.id(), field.value()) != null) {
                throw new AzqrException("Field " + field.id() + " appears twice in " + where);
            }
        }
        return map;
    }

    private static String required(Map<String, String> fields, String id) {
        String value = fields.get(id);
        if (value == null) {
            throw new AzqrException("Required field " + id + " is missing");
        }
        return value;
    }

    private static BigDecimal amount(String text) {
        if (text == null) {
            return null;
        }
        if (!text.matches("\\d+(\\.\\d{1,2})?")) {
            throw new AzqrException("Amount (54) is not a number with at most two decimals: " + text);
        }
        return new BigDecimal(text);
    }

    private static LocalDateTime time(String text, String field) {
        if (text == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(text, AzqrCode.TIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw new AzqrException("Field " + field + " is not in YYYYMMDDhhmmss format: " + text);
        }
    }
}
