package io.github.rovshandev.azqr.tlv;

import io.github.rovshandev.azqr.AzqrException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TlvCodecTest {

    @Test
    void encodesIdLengthAndValue() {
        assertThat(new Tlv("53", "944").encode()).isEqualTo("5303944");
        assertThat(TlvCodec.encode(List.of(new Tlv("00", "01"), new Tlv("58", "AZ")))).isEqualTo("0002015802AZ");
    }

    @Test
    void lengthCountsCharactersNotBytes() {
        Tlv city = new Tlv("02", "Bakı");

        assertThat(city.length()).isEqualTo(4);
        assertThat(city.encode()).isEqualTo("0204Bakı");
        assertThat(TlvCodec.decode("0204Bakı0002az")).containsExactly(city, new Tlv("00", "az"));
    }

    @Test
    void decodeReadsWhatEncodeWrote() {
        List<Tlv> fields = List.of(new Tlv("26", "000201040201"), new Tlv("59", "Kafe Lezzet"));

        assertThat(TlvCodec.decode(TlvCodec.encode(fields))).isEqualTo(fields);
    }

    @Test
    void rejectsTruncatedText() {
        assertThatThrownBy(() -> TlvCodec.decode("5910Kafe")).isInstanceOf(AzqrException.class)
                .hasMessageContaining("text ends earlier");
        assertThatThrownBy(() -> TlvCodec.decode("59")).isInstanceOf(AzqrException.class);
        assertThatThrownBy(() -> TlvCodec.decode("59XXabc")).isInstanceOf(AzqrException.class)
                .hasMessageContaining("bad length");
    }

    @Test
    void rejectsBadFields() {
        assertThatThrownBy(() -> new Tlv("5", "x")).isInstanceOf(AzqrException.class);
        assertThatThrownBy(() -> new Tlv("59", "")).isInstanceOf(AzqrException.class);
        assertThatThrownBy(() -> new Tlv("59", "x".repeat(100))).isInstanceOf(AzqrException.class);
    }

    @Test
    void crcMatchesTheStandardCheckValue() {
        assertThat(Crc16.of("123456789")).isEqualTo("29B1");
        assertThat(Crc16.of("")).isEqualTo("FFFF");
    }
}
