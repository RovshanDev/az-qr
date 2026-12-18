package io.github.rovshandev.azqr;

import io.github.rovshandev.azqr.tlv.Crc16;
import io.github.rovshandev.azqr.tlv.Tlv;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AzqrTest {

    private static AzqrBuilder cafeSticker() {
        return Azqr.staticCode()
                .merchantId("123456789")
                .mcc("5812")
                .merchantName("Kafe Lezzet")
                .merchantCity("Baku");
    }

    private static AzqrBuilder cafeOrder() {
        return Azqr.dynamicCode()
                .merchantId("123456789")
                .mcc("5812")
                .merchantName("Kafe Lezzet")
                .merchantCity("Baku")
                .amount(new BigDecimal("12.40"))
                .referenceNumber("ORD-1042");
    }

    @Test
    void staticCodeMatchesAPayloadBuiltByHand() {
        // Built field by field and checked with an independent CRC implementation (see README).
        String expected = "000201" + "010211" + "2612000201040201" + "27190002010109123456789"
                + "52045812" + "5303944" + "5802AZ" + "5911Kafe Lezzet" + "6004Baku" + "6304D0F1";

        assertThat(cafeSticker().build().toPayload()).isEqualTo(expected);
    }

    @Test
    void payloadEndsWithTheCrcOfEverythingBeforeIt() {
        String payload = cafeOrder().build().toPayload();
        String body = payload.substring(0, payload.length() - 4);

        assertThat(body).endsWith("6304");
        assertThat(payload).endsWith(Crc16.of(body));
    }

    @Test
    void dynamicCodeGetsAUniqueIdAndKeepsAmountAndReference() {
        AzqrCode code = cafeOrder().build();

        assertThat(code.initiation()).isEqualTo(PointOfInitiation.DYNAMIC);
        assertThat(code.qrUniqueId()).matches("[A-Z0-9]{20}");
        assertThat(code.terminalType()).isEqualTo(TerminalType.WEBSITE);
        assertThat(code.toPayload()).contains("010212", "540512.40", "0508ORD-1042");
        assertThat(cafeOrder().build().qrUniqueId()).isNotEqualTo(code.qrUniqueId());
    }

    @Test
    void parseReadsBackEveryField() {
        AzqrCode original = cafeOrder()
                .bic("AIIB")
                .createdAt(LocalDateTime.of(2026, 12, 18, 14, 5, 0))
                .expiresAt(LocalDateTime.of(2026, 12, 18, 14, 20, 0))
                .invoiceNumber("INV-7")
                .paymentDescription("2 coffee")
                .postalCode("AZ1000")
                .alternateLanguage("az", "Kafe Ləzzət", "Bakı")
                .extraField("80", "custom")
                .build();

        AzqrCode parsed = Azqr.parse(original.toPayload());

        assertThat(parsed).isEqualTo(original);
        assertThat(parsed.alternateLanguage().name()).isEqualTo("Kafe Ləzzət");
        assertThat(parsed.extraFields()).containsExactly(new Tlv("80", "custom"));
    }

    @Test
    void amountIsAlwaysWrittenWithTwoDecimals() {
        AzqrCode code = cafeOrder().amount(new BigDecimal("5")).build();

        assertThat(code.amount()).isEqualByComparingTo("5.00");
        assertThat(code.toPayload()).contains("54045.00");
    }

    @Test
    void parseRejectsAChangedPayload() {
        String payload = cafeOrder().build().toPayload();
        String tampered = payload.replace("540512.40", "540519.40");

        assertThatThrownBy(() -> Azqr.parse(tampered))
                .isInstanceOf(AzqrException.class)
                .hasMessageContaining("CRC does not match");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "hello", "000201", "0002020102116304ABCD"})
    void parseRejectsTextThatIsNotAnAzqrCode(String text) {
        assertThatThrownBy(() -> Azqr.parse(text)).isInstanceOf(AzqrException.class);
    }

    @Test
    void staticCodeCannotUseIbanOrBic() {
        assertThatThrownBy(() -> cafeSticker().iban("AZ21NABZ00000000137010001944").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("Merchant ID");
        assertThatThrownBy(() -> cafeSticker().bic("AIIB").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("BIC");
        assertThatThrownBy(() -> cafeSticker().qrUniqueId("ABCDEFGHIJ0123456789").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("unique ID");
    }

    @Test
    void dynamicCodeMayUseIban() {
        AzqrCode code = cafeOrder().iban("AZ21NABZ00000000137010001944").build();

        assertThat(Azqr.parse(code.toPayload()).merchantIdType()).isEqualTo(MerchantIdType.IBAN);
    }

    @Test
    void merchantNameMustBeAsciiAndShort() {
        assertThatThrownBy(() -> cafeSticker().merchantName("Kafe Ləzzət").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("ASCII");
        assertThatThrownBy(() -> cafeSticker().merchantName("A".repeat(26)).build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("25");
        assertThatThrownBy(() -> cafeSticker().merchantCity("Baku Absheron Peninsula").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("15");
    }

    @Test
    void amountRules() {
        assertThatThrownBy(() -> cafeOrder().amount(new BigDecimal("1.005")).build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("two decimals");
        assertThatThrownBy(() -> cafeOrder().amount(BigDecimal.ZERO).build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("greater than zero");
    }

    @Test
    void requiredFieldsAreChecked() {
        assertThatThrownBy(() -> Azqr.staticCode().mcc("5812").merchantName("X").merchantCity("Baku").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("27/01");
        assertThatThrownBy(() -> cafeSticker().mcc("58").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("MCC");
    }

    @Test
    void fieldsOwnedByTheLibraryCannotBeAddedAsExtras() {
        assertThatThrownBy(() -> cafeSticker().extraField("54", "1.00").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("54");
        assertThatThrownBy(() -> cafeSticker().extraField("80", "a").extraField("80", "b").build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("twice");
    }

    @Test
    void expiryMustBeAfterCreation() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 18, 14, 0);

        assertThatThrownBy(() -> cafeOrder().createdAt(now).expiresAt(now.minusMinutes(1)).build())
                .isInstanceOf(AzqrException.class).hasMessageContaining("26/07");
    }
}
