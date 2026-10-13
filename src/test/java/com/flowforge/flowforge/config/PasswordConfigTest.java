package com.flowforge.flowforge.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordConfigTest {

    private final PasswordConfig passwordConfig = new PasswordConfig();

    @Test
    void passwordEncoderShouldReturnBCryptPasswordEncoderInstance() {
        // Act
        PasswordEncoder encoder = passwordConfig.passwordEncoder();

        // Assert
        assertThat(encoder).isNotNull();
        assertThat(encoder).isInstanceOf(BCryptPasswordEncoder.class);
    }

    @Test
    void passwordEncoderShouldSuccessfullyEncodeAndVerifyPasswords() {
        // Arrange
        PasswordEncoder encoder = passwordConfig.passwordEncoder();
        String rawPassword = "SecurePassword2026!";

        // Act
        String encoded = encoder.encode(rawPassword);

        // Assert
        assertThat(encoded).isNotEmpty().isNotEqualTo(rawPassword);
        assertThat(encoder.matches(rawPassword, encoded)).isTrue();
        assertThat(encoder.matches("WrongPassword", encoded)).isFalse();
    }
}
