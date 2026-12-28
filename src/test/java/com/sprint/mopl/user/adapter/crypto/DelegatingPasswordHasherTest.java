package com.sprint.mopl.user.adapter.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

class DelegatingPasswordHasherTest {

    private final DelegatingPasswordHasher hasher =
            new DelegatingPasswordHasher(
                    PasswordEncoderFactories.createDelegatingPasswordEncoder());

    @Test
    @DisplayName("해싱 후 원문은 일치하고 다른 문자열은 불일치한다")
    void hashAndMatches() {
        String encoded = hasher.hash("Pass1234!");

        assertThat(encoded).isNotEqualTo("Pass1234!");
        assertThat(hasher.matches("Pass1234!", encoded)).isTrue();
        assertThat(hasher.matches("Wrong1234!", encoded)).isFalse();
    }

    @Test
    @DisplayName("72바이트 초과 입력은 절단 오매칭 없이 false를 반환한다")
    void matches_returnsFalseWhenExceeding72Bytes() {
        String exactly72 = "a".repeat(72);
        String encoded = hasher.hash(exactly72);

        assertThat(hasher.matches(exactly72, encoded)).isTrue();
        assertThat(hasher.matches(exactly72 + "x", encoded)).isFalse();
    }

    @Test
    @DisplayName("소셜 계정처럼 저장 해시가 없거나 입력이 null이면 false를 반환한다")
    void matches_returnsFalseWhenEncodedIsNull() {
        assertThat(hasher.matches("Pass1234!", null)).isFalse();
        assertThat(hasher.matches("Pass1234!", " ")).isFalse();
        assertThat(hasher.matches(null, "{bcrypt}hash")).isFalse();
    }
}
