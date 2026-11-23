package com.hotel.reservation.user.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StrongPasswordValidatorTest {

    private final StrongPasswordValidator validator = new StrongPasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = { "Abcdefg1", "Sunrise-Garden-7", "pässWörd1Ä", "Aa1 with spaces ok" })
    void acceptsStrongPasswords(String password) {
        assertThat(validator.isValid(password, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = { "Abcdef1", "abcdefg1", "ABCDEFG1", "Abcdefgh", "12345678", "        " + "a" })
    void rejectsWeakPasswords(String password) {
        assertThat(validator.isValid(password, null)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   " })
    void blankIsLeftToNotBlank(String password) {
        assertThat(validator.isValid(password, null)).isTrue();
    }

    @Test
    void limitsLengthInBytesBecauseBcryptStopsAt72() {
        assertThat(validator.isValid("Aa1" + "x".repeat(69), null)).isTrue();   // 72 bytes
        assertThat(validator.isValid("Aa1" + "x".repeat(70), null)).isFalse();  // 73 bytes
        assertThat(validator.isValid("Aa1" + "é".repeat(35), null)).isFalse();  // 73 bytes, 38 chars
    }
}
