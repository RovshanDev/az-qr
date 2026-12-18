package io.github.rovshandev.azqr;

/** Field 26, sub-field 04: where the code is shown to the payer. */
public enum TerminalType {
    STICKER("01"),
    POS("02"),
    SELF_SERVICE("03"),
    ATM("04"),
    WEBSITE("05"),
    MOBILE_APP("06"),
    OTHER("07");

    private final String code;

    TerminalType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static TerminalType fromCode(String code) {
        for (TerminalType value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new AzqrException("Unknown terminal type (field 26/04): " + code);
    }
}
