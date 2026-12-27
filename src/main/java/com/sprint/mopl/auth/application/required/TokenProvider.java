package com.sprint.mopl.auth.application.required;

import com.sprint.mopl.global.type.Role;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface TokenProvider {

    String generateAccessToken(UUID userId, String email, Role role, UUID sessionId);

    String generateRefreshToken(UUID userId, String email, Role role, UUID sessionId);

    Optional<VerifiedToken> parseAccessToken(String token);

    Optional<VerifiedToken> parseRefreshToken(String token);

    Duration refreshTokenExpiration();
}
