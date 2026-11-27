package com.electricity.billing.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NumberToWordsTest {

    @ParameterizedTest(name = "{0} -> \"{1}\"")
    @CsvSource({
            "0, Rupees Zero Only",
            "50, Rupees Fifty Only",
            "350, Rupees Three Hundred Fifty Only",
            "355, Rupees Three Hundred Fifty Five Only",
            "850, Rupees Eight Hundred Fifty Only",
            "857, Rupees Eight Hundred Fifty Seven Only",
            "1150, Rupees One Thousand One Hundred Fifty Only",
            "1200, Rupees One Thousand Two Hundred Only",
            "700150, Rupees Seven Lakh One Hundred Fifty Only",
            "699450, Rupees Six Lakh Ninety Nine Thousand Four Hundred Fifty Only",
            "12345678, Rupees One Crore Twenty Three Lakh Forty Five Thousand Six Hundred Seventy Eight Only"
    })
    @DisplayName("Rupee amounts are spelled out using the Indian numbering system")
    void indianNumbering(long amount, String expected) {
        assertThat(NumberToWords.rupees(amount)).isEqualTo(expected);
    }

    @Test
    @DisplayName("Negative amounts are rejected")
    void negativeRejected() {
        assertThatThrownBy(() -> NumberToWords.rupees(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
