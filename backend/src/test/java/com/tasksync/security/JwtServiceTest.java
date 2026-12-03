package com.tasksync.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {
    private final JwtService jwt = new JwtService("test-only-secret-key-with-at-least-32-bytes-for-jwt", 3600);

    @Test
    void issuedTokenContainsTheExpectedSubjectAndExpirationSeconds() {
        String token = jwt.issue("alice@example.com");
        assertThat(jwt.subject(token)).isEqualTo("alice@example.com");
        assertThat(jwt.expiresIn()).isEqualTo(3600);
    }

    @Test
    void modifiedTokenIsRejected() {
        String token = jwt.issue("alice@example.com");
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertThatThrownBy(() -> jwt.subject(tampered)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void weakSecretIsRejectedAtConstruction() {
        assertThatThrownBy(() -> new JwtService("too-short", 3600))
                .isInstanceOf(IllegalStateException.class);
    }
}
