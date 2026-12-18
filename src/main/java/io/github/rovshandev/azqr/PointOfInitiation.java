package io.github.rovshandev.azqr;

/** Field 01. A static code is printed once; a dynamic code is made for one payment. */
public enum PointOfInitiation {
    STATIC("11"),
    DYNAMIC("12");

    private final String code;

    PointOfInitiation(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static PointOfInitiation fromCode(String code) {
        for (PointOfInitiation value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new AzqrException("Unknown point of initiation (field 01): " + code);
    }
}
