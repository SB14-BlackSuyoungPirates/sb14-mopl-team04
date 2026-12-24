package com.sprint.mopl.global.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MaxUtf8BytesValidatorTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private record Sample(@MaxUtf8Bytes(72) String password) {}

    @Test
    @DisplayName("영어 72자·한글 24자(72바이트)·null은 통과한다")
    void validWithin72Utf8Bytes() {
        assertThat(validator.validate(new Sample(null))).isEmpty();
        assertThat(validator.validate(new Sample("a".repeat(72)))).isEmpty();
        assertThat(validator.validate(new Sample("가".repeat(24)))).isEmpty();
    }

    @Test
    @DisplayName("영어 73자·한글 25자(75바이트)는 검증 실패한다")
    void invalidWhenExceeding72Utf8Bytes() {
        assertThat(validator.validate(new Sample("a".repeat(73)))).hasSize(1);
        assertThat(validator.validate(new Sample("가".repeat(25)))).hasSize(1);
    }
}
