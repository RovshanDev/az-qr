package io.github.rovshandev.azqr;

import io.github.rovshandev.azqr.tlv.Crc16;
import io.github.rovshandev.azqr.tlv.Tlv;
import io.github.rovshandev.azqr.tlv.TlvCodec;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The content of one AZQR code. Every rule is checked in the constructor,
 * so an {@code AzqrCode} object that exists is always valid.
 *
 * <p>Create one with {@link Azqr#staticCode()} or {@link Azqr#dynamicCode()},
 * turn it into the text for the QR image with {@link #toPayload()},
 * and read it back with {@link Azqr#parse(String)}.
 *
 * @param initiation       field 01: static or dynamic
 * @param qrUniqueId       field 26/03: 20 letters or digits; required for dynamic codes, absent for static ones
 * @param terminalType     field 26/04: where the code is shown
 * @param createdAt        field 26/06, optional
 * @param expiresAt        field 26/07, optional
 * @param merchantIdType   field 27/00
 * @param merchantId       field 27/01: Merchant ID from the AZQR provider (bank) or IBAN, up to 28 characters
 * @param bic              field 27/02: first four letters of the bank's BIC, optional, not allowed in static codes
 * @param mcc              field 52: merchant category code, four digits (for example 5812 for restaurants)
 * @param currency         field 53: ISO 4217 numeric code, 944 for AZN
 * @param amount           field 54: amount with at most two decimals; {@code null} when the payer types the amount
 * @param countryCode      field 58: AZ
 * @param merchantName     field 59: up to 25 ASCII characters (use {@link #alternateLanguage} for Azerbaijani letters)
 * @param merchantCity     field 60: up to 15 ASCII characters
 * @param postalCode       field 61, optional
 * @param additionalData   field 62, optional
 * @param alternateLanguage field 64, optional
 * @param extraFields      other top-level fields this library does not model (for example 02-25, 28-51), kept as they are
 */
public record AzqrCode(
        PointOfInitiation initiation,
        String qrUniqueId,
        TerminalType terminalType,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        MerchantIdType merchantIdType,
        String merchantId,
        String bic,
        String mcc,
        String currency,
        BigDecimal amount,
        String countryCode,
        String merchantName,
        String merchantCity,
        String postalCode,
        AdditionalData additionalData,
        AlternateLanguage alternateLanguage,
        List<Tlv> extraFields) {

    public static final String PAYLOAD_FORMAT = "01";
    public static final String TEMPLATE_VERSION = "01";
    public static final String AZN = "944";
    static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public AzqrCode {
        require(initiation != null, "Point of initiation (01) is required");
        require(terminalType != null, "Terminal type (26/04) is required");
        require(merchantIdType != null, "Merchant identifier type (27/00) is required");
        require(merchantId != null && !merchantId.isBlank() && merchantId.length() <= 28,
                "Merchant identifier (27/01) must have 1-28 characters");
        require(mcc != null && mcc.matches("\\d{4}"), "MCC (52) must be four digits: " + mcc);
        require(currency != null && currency.matches("\\d{3}"), "Currency (53) must be three digits: " + currency);
        require(countryCode != null && countryCode.matches("[A-Z]{2}"), "Country (58) must be two capital letters");
        requireAscii(merchantName, 25, "Merchant name (59)");
        requireAscii(merchantCity, 15, "Merchant city (60)");
        if (postalCode != null) {
            requireAscii(postalCode, 10, "Postal code (61)");
        }
        if (bic != null) {
            require(bic.matches("[A-Z]{4}"), "BIC (27/02) must be the first four capital letters of the bank's BIC");
        }

        if (initiation == PointOfInitiation.STATIC) {
            require(qrUniqueId == null, "A static code has no QR unique ID (26/03)");
            require(merchantIdType == MerchantIdType.MERCHANT_ID, "A static code must use a Merchant ID, not an IBAN");
            require(bic == null, "A static code has no BIC (27/02)");
        } else {
            require(qrUniqueId != null && qrUniqueId.matches("[A-Za-z0-9]{20}"),
                    "A dynamic code needs a QR unique ID (26/03) of 20 letters or digits");
        }

        if (amount != null) {
            require(amount.signum() > 0, "Amount (54) must be greater than zero");
            require(amount.stripTrailingZeros().scale() <= 2, "Amount (54) has more than two decimals: " + amount);
            amount = amount.setScale(2);
            require(amount.toPlainString().length() <= 13, "Amount (54) is longer than 13 characters");
        }
        if (createdAt != null && expiresAt != null) {
            require(expiresAt.isAfter(createdAt), "Expiry time (26/07) must be after creation time (26/06)");
        }
        createdAt = createdAt == null ? null : createdAt.withNano(0);
        expiresAt = expiresAt == null ? null : expiresAt.withNano(0);

        extraFields = extraFields == null ? List.of() : List.copyOf(extraFields);
        Set<String> seen = new HashSet<>();
        for (Tlv field : extraFields) {
            require(isExtraFieldId(field.id()), "Field " + field.id() + " is set by this library and cannot be an extra field");
            require(seen.add(field.id()), "Extra field " + field.id() + " appears twice");
        }
    }

    /** IDs that the caller may add as they are: scheme fields, reserved templates and the tip/fee fields. */
    static boolean isExtraFieldId(String id) {
        int n = Integer.parseInt(id);
        return (n >= 2 && n <= 25) || (n >= 28 && n <= 51) || (n >= 55 && n <= 57) || n >= 65;
    }

    /** The text to put into the QR image, ending with the CRC (field 63). */
    public String toPayload() {
        List<Tlv> fields = new ArrayList<>();
        fields.add(new Tlv("00", PAYLOAD_FORMAT));
        fields.add(new Tlv("01", initiation.code()));
        fields.add(new Tlv("26", TlvCodec.encode(basicInformation())));
        fields.add(new Tlv("27", TlvCodec.encode(merchantIdentifier())));
        fields.add(new Tlv("52", mcc));
        fields.add(new Tlv("53", currency));
        if (amount != null) {
            fields.add(new Tlv("54", amount.toPlainString()));
        }
        fields.add(new Tlv("58", countryCode));
        fields.add(new Tlv("59", merchantName));
        fields.add(new Tlv("60", merchantCity));
        if (postalCode != null) {
            fields.add(new Tlv("61", postalCode));
        }
        if (additionalData != null && !additionalData.toFields().isEmpty()) {
            fields.add(new Tlv("62", TlvCodec.encode(additionalData.toFields())));
        }
        if (alternateLanguage != null) {
            fields.add(new Tlv("64", TlvCodec.encode(alternateLanguage.toFields())));
        }
        fields.addAll(extraFields);
        fields.sort(Comparator.comparing(Tlv::id));

        String withoutCrc = TlvCodec.encode(fields) + "6304";
        return withoutCrc + Crc16.of(withoutCrc);
    }

    private List<Tlv> basicInformation() {
        List<Tlv> fields = new ArrayList<>();
        fields.add(new Tlv("00", TEMPLATE_VERSION));
        if (qrUniqueId != null) {
            fields.add(new Tlv("03", qrUniqueId));
        }
        fields.add(new Tlv("04", terminalType.code()));
        if (createdAt != null) {
            fields.add(new Tlv("06", createdAt.format(TIME_FORMAT)));
        }
        if (expiresAt != null) {
            fields.add(new Tlv("07", expiresAt.format(TIME_FORMAT)));
        }
        return fields;
    }

    private List<Tlv> merchantIdentifier() {
        List<Tlv> fields = new ArrayList<>();
        fields.add(new Tlv("00", merchantIdType.code()));
        fields.add(new Tlv("01", merchantId));
        if (bic != null) {
            fields.add(new Tlv("02", bic));
        }
        return fields;
    }

    static void require(boolean condition, String message) {
        if (!condition) {
            throw new AzqrException(message);
        }
    }

    static void requireAscii(String value, int maxLength, String name) {
        require(value != null && !value.isBlank(), name + " is required");
        require(value.length() <= maxLength, name + " is longer than " + maxLength + " characters: " + value);
        require(value.chars().allMatch(c -> c >= 0x20 && c <= 0x7E),
                name + " may only contain ASCII letters, digits and punctuation: " + value);
    }

    /**
     * Field 62. Every value is optional and has at most 25 ASCII characters.
     *
     * @param invoiceNumber      62/01
     * @param referenceNumber    62/05, for example the order number
     * @param terminalNumber     62/07
     * @param paymentDescription 62/08
     */
    public record AdditionalData(String invoiceNumber, String referenceNumber, String terminalNumber,
                                 String paymentDescription) {

        public AdditionalData {
            check(invoiceNumber, "Invoice number (62/01)");
            check(referenceNumber, "Reference number (62/05)");
            check(terminalNumber, "Terminal number (62/07)");
            check(paymentDescription, "Payment description (62/08)");
        }

        private static void check(String value, String name) {
            if (value != null) {
                requireAscii(value, 25, name);
            }
        }

        List<Tlv> toFields() {
            List<Tlv> fields = new ArrayList<>();
            if (invoiceNumber != null) {
                fields.add(new Tlv("01", invoiceNumber));
            }
            if (referenceNumber != null) {
                fields.add(new Tlv("05", referenceNumber));
            }
            if (terminalNumber != null) {
                fields.add(new Tlv("07", terminalNumber));
            }
            if (paymentDescription != null) {
                fields.add(new Tlv("08", paymentDescription));
            }
            return fields;
        }
    }

    /**
     * Field 64: the name and city in another language, for example with Azerbaijani letters.
     *
     * @param language ISO 639-1 code, for example "az"
     * @param name     up to 25 characters, any letters
     * @param city     up to 15 characters, optional
     */
    public record AlternateLanguage(String language, String name, String city) {

        public AlternateLanguage {
            require(language != null && language.matches("[a-z]{2}"), "Language (64/00) must be two small letters, like az");
            require(name != null && !name.isBlank() && length(name) <= 25, "Alternate name (64/01) must have 1-25 characters");
            require(city == null || (!city.isBlank() && length(city) <= 15), "Alternate city (64/02) must have 1-15 characters");
        }

        private static int length(String text) {
            return text.codePointCount(0, text.length());
        }

        List<Tlv> toFields() {
            List<Tlv> fields = new ArrayList<>();
            fields.add(new Tlv("00", language));
            fields.add(new Tlv("01", name));
            if (city != null) {
                fields.add(new Tlv("02", city));
            }
            return fields;
        }
    }
}
