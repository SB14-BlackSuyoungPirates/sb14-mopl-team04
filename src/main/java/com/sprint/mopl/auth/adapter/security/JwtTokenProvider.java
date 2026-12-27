package com.sprint.mopl.auth.adapter.security;

import com.sprint.mopl.auth.application.required.TokenProvider;
import com.sprint.mopl.auth.application.required.VerifiedToken;
import com.sprint.mopl.global.type.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider implements TokenProvider {

    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_SID = "sid";
    private static final String CLAIM_TYPE = "type";
    private static final String TYPE_ACCESS = "ACCESS";
    private static final String TYPE_REFRESH = "REFRESH";

    private final SecretKey secretKey;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtTokenProvider(JwtProperties properties, Clock clock) {
        this.secretKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public String generateAccessToken(UUID userId, String email, Role role, UUID sessionId) {
        return buildToken(
                userId, email, role, sessionId, TYPE_ACCESS, properties.accessTokenExpiration());
    }

    @Override
    public String generateRefreshToken(UUID userId, String email, Role role, UUID sessionId) {
        return buildToken(
                userId, email, role, sessionId, TYPE_REFRESH, properties.refreshTokenExpiration());
    }

    @Override
    public Optional<VerifiedToken> parseAccessToken(String token) {
        return parse(token, TYPE_ACCESS);
    }

    @Override
    public Optional<VerifiedToken> parseRefreshToken(String token) {
        return parse(token, TYPE_REFRESH);
    }

    @Override
    public Duration refreshTokenExpiration() {
        return properties.refreshTokenExpiration();
    }

    private String buildToken(
            UUID userId,
            String email,
            Role role,
            UUID sessionId,
            String type,
            Duration expiration) {
        throw new UnsupportedOperationException();
    }

    private Optional<VerifiedToken> parse(String token, String expectedType) {
        throw new UnsupportedOperationException();
    }

    private Optional<VerifiedToken> toVerifiedToken(Claims claims) {
        String subject = claims.getSubject();
        String email = claims.get(CLAIM_EMAIL, String.class);
        String roleName = claims.get(CLAIM_ROLE, String.class);
        String sessionId = claims.get(CLAIM_SID, String.class);
        String jti = claims.getId();
        if (subject == null
                || email == null
                || roleName == null
                || sessionId == null
                || jti == null) {
            return Optional.empty();
        }
        return Optional.of(
                new VerifiedToken(
                        UUID.fromString(subject),
                        email,
                        Role.valueOf(roleName),
                        UUID.fromString(sessionId),
                        jti));
    }
}
