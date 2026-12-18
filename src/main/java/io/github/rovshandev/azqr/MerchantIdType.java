package io.github.rovshandev.azqr;

/** Field 27, sub-field 00: how the merchant is identified. A static code may only use a Merchant ID. */
public enum MerchantIdType {
    MERCHANT_ID("01"),
    IBAN("02");

    private final String code;

    MerchantIdType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static MerchantIdType fromCode(String code) {
        for (MerchantIdType value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new AzqrException("Unknown merchant identifier type (field 27/00): " + code);
    }
}
