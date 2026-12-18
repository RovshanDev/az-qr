package io.github.rovshandev.azqr;

import io.github.rovshandev.azqr.tlv.Tlv;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Collects the fields of an AZQR code step by step. {@link #build()} checks them all at once.
 * Get a builder from {@link Azqr#staticCode()} or {@link Azqr#dynamicCode()}.
 */
public final class AzqrBuilder {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PointOfInitiation initiation;
    private String qrUniqueId;
    private TerminalType terminalType = TerminalType.STICKER;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private MerchantIdType merchantIdType = MerchantIdType.MERCHANT_ID;
    private String merchantId;
    private String bic;
    private String mcc;
    private String currency = AzqrCode.AZN;
    private BigDecimal amount;
    private String merchantName;
    private String merchantCity;
    private String postalCode;
    private String invoiceNumber;
    private String referenceNumber;
    private String terminalNumber;
    private String paymentDescription;
    private AzqrCode.AlternateLanguage alternateLanguage;
    private final List<Tlv> extraFields = new ArrayList<>();

    AzqrBuilder(PointOfInitiation initiation) {
        this.initiation = initiation;
        if (initiation == PointOfInitiation.DYNAMIC) {
            this.terminalType = TerminalType.WEBSITE;
        }
    }

    public AzqrBuilder merchantId(String merchantId) {
        this.merchantIdType = MerchantIdType.MERCHANT_ID;
        this.merchantId = merchantId;
        return this;
    }

    public AzqrBuilder iban(String iban) {
        this.merchantIdType = MerchantIdType.IBAN;
        this.merchantId = iban;
        return this;
    }

    public AzqrBuilder bic(String firstFourLetters) {
        this.bic = firstFourLetters;
        return this;
    }

    public AzqrBuilder mcc(String mcc) {
        this.mcc = mcc;
        return this;
    }

    public AzqrBuilder currency(String isoNumericCode) {
        this.currency = isoNumericCode;
        return this;
    }

    public AzqrBuilder amount(BigDecimal amount) {
        this.amount = amount;
        return this;
    }

    public AzqrBuilder merchantName(String asciiName) {
        this.merchantName = asciiName;
        return this;
    }

    public AzqrBuilder merchantCity(String asciiCity) {
        this.merchantCity = asciiCity;
        return this;
    }

    public AzqrBuilder postalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public AzqrBuilder terminalType(TerminalType terminalType) {
        this.terminalType = terminalType;
        return this;
    }

    /** Sets the 20-character unique ID of a dynamic code. If you never call this, a random one is made. */
    public AzqrBuilder qrUniqueId(String qrUniqueId) {
        this.qrUniqueId = qrUniqueId;
        return this;
    }

    public AzqrBuilder createdAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public AzqrBuilder expiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
        return this;
    }

    public AzqrBuilder invoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
        return this;
    }

    public AzqrBuilder referenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
        return this;
    }

    public AzqrBuilder terminalNumber(String terminalNumber) {
        this.terminalNumber = terminalNumber;
        return this;
    }

    public AzqrBuilder paymentDescription(String paymentDescription) {
        this.paymentDescription = paymentDescription;
        return this;
    }

    /** Field 64, for example {@code alternateLanguage("az", "Kafe Ləzzət", "Bakı")}. */
    public AzqrBuilder alternateLanguage(String language, String name, String city) {
        this.alternateLanguage = new AzqrCode.AlternateLanguage(language, name, city);
        return this;
    }

    /** Adds a field this library does not model, for example a payment-scheme field from your bank. */
    public AzqrBuilder extraField(String id, String value) {
        this.extraFields.add(new Tlv(id, value));
        return this;
    }

    /**
     * Checks every field and returns the code.
     *
     * @throws AzqrException if a field breaks the rules
     */
    public AzqrCode build() {
        String uniqueId = qrUniqueId;
        if (initiation == PointOfInitiation.DYNAMIC && uniqueId == null) {
            uniqueId = randomUniqueId();
        }
        AzqrCode.AdditionalData additional = null;
        if (invoiceNumber != null || referenceNumber != null || terminalNumber != null || paymentDescription != null) {
            additional = new AzqrCode.AdditionalData(invoiceNumber, referenceNumber, terminalNumber, paymentDescription);
        }
        return new AzqrCode(initiation, uniqueId, terminalType, createdAt, expiresAt,
                merchantIdType, merchantId, bic, mcc, currency, amount, "AZ",
                merchantName, merchantCity, postalCode, additional, alternateLanguage, extraFields);
    }

    static String randomUniqueId() {
        StringBuilder id = new StringBuilder(20);
        for (int i = 0; i < 20; i++) {
            id.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return id.toString();
    }
}
