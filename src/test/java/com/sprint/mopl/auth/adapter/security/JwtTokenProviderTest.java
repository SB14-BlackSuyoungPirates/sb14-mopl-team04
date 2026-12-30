package com.sprint.mopl.auth.adapter.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.auth.application.required.VerifiedToken;
import com.sprint.mopl.global.type.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "mopl-test-jwt-secret-key-at-least-32-bytes-long";
    private static final Instant BASE = Instant.parse("2026-12-24T00:00:00Z");

    private JwtTokenProvider providerAt(Instant instant) {
        JwtProperties properties =
                new JwtProperties(SECRET, Duration.ofMinutes(30), Duration.ofDays(7), false);
        return new JwtTokenProvider(properties, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Access·Refresh 발급 후 각자 파싱되고, 타입을 바꿔 쓰면 거부된다")
    void generateAndRejectCrossType() {
        JwtTokenProvider provider = providerAt(BASE);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();

        String access = provider.generateAccessToken(userId, "u@mopl.io", Role.ADMIN, sessionId);
        String refresh = provider.generateRefreshToken(userId, "u@mopl.io", Role.ADMIN, sessionId);

        Optional<VerifiedToken> parsed = provider.parseAccessToken(access);
        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(userId);
        assertThat(parsed.get().email()).isEqualTo("u@mopl.io");
        assertThat(parsed.get().role()).isEqualTo(Role.ADMIN);
        assertThat(parsed.get().sessionId()).isEqualTo(sessionId);
        assertThat(provider.parseRefreshToken(refresh)).isPresent();

        assertThat(provider.parseAccessToken(refresh)).isEmpty();
        assertThat(provider.parseRefreshToken(access)).isEmpty();
    }

    @Test
    @DisplayName("같은 시각에 발급해도 jti가 달라 토큰 문자열이 다르다")
    void tokensHaveDistinctJti() {
        JwtTokenProvider provider = providerAt(BASE);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();

        String first = provider.generateRefreshToken(userId, "u@mopl.io", Role.USER, sessionId);
        String second = provider.generateRefreshToken(userId, "u@mopl.io", Role.USER, sessionId);

        assertThat(first).isNotEqualTo(second);
        assertThat(provider.parseRefreshToken(first).orElseThrow().jti())
                .isNotEqualTo(provider.parseRefreshToken(second).orElseThrow().jti());
    }

    @Test
    @DisplayName("만료 시각이 지났거나 서명이 위조된 토큰은 거부된다")
    void expiredOrTamperedTokenRejected() {
        String access =
                providerAt(BASE)
                        .generateAccessToken(
                                UUID.randomUUID(), "u@mopl.io", Role.USER, UUID.randomUUID());

        assertThat(providerAt(BASE.plus(Duration.ofMinutes(29))).parseAccessToken(access))
                .isPresent();
        assertThat(providerAt(BASE.plus(Duration.ofMinutes(31))).parseAccessToken(access))
                .isEmpty();
        assertThat(providerAt(BASE).parseAccessToken(access + "tampered")).isEmpty();
    }

    @Test
    @DisplayName("빈 문자열·깨진 문자열·exp 없는 토큰은 예외 없이 거부된다")
    void blankMalformedOrNoExpirationTokenRejected() {
        JwtTokenProvider provider = providerAt(BASE);
        String noExpiration =
                Jwts.builder()
                        .id(UUID.randomUUID().toString())
                        .subject(UUID.randomUUID().toString())
                        .claim("email", "u@mopl.io")
                        .claim("role", Role.USER.name())
                        .claim("sid", UUID.randomUUID().toString())
                        .claim("type", "ACCESS")
                        .issuedAt(Date.from(BASE))
                        .signWith(
                                Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)),
                                Jwts.SIG.HS256)
                        .compact();

        assertThat(provider.parseAccessToken(null)).isEmpty();
        assertThat(provider.parseAccessToken(" ")).isEmpty();
        assertThat(provider.parseAccessToken("not-a-jwt")).isEmpty();
        assertThat(provider.parseAccessToken(noExpiration)).isEmpty();
    }
}
