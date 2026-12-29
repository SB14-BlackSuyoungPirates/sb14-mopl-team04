package com.sprint.mopl.auth.application.required;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionStore {

    Optional<UUID> saveAndReturnPreviousSession(
            UUID userId, UUID sessionId, String refreshToken, Duration ttl);

    boolean isActive(UUID userId, UUID sessionId);

    Optional<UUID> delete(UUID userId);
}
