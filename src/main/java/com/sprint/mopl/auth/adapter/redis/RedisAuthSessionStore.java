package com.sprint.mopl.auth.adapter.redis;

import com.sprint.mopl.auth.application.required.AuthSessionStore;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RedisAuthSessionStore implements AuthSessionStore {

    private static final String KEY_PREFIX = "auth:session:{";
    private static final String KEY_SUFFIX = "}";
    private static final String FIELD_SID = "sid";

    private static final DefaultRedisScript<String> SAVE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local prevSid = redis.call('HGET', KEYS[1], 'sid')
                    redis.call('HSET', KEYS[1], 'sid', ARGV[1], 'refreshHash', ARGV[2])
                    redis.call('PEXPIRE', KEYS[1], ARGV[3])
                    if prevSid then
                        return prevSid
                    end
                    return ''
                    """,
                    String.class);

    private static final DefaultRedisScript<String> DELETE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local prevSid = redis.call('HGET', KEYS[1], 'sid')
                    redis.call('DEL', KEYS[1])
                    if prevSid then
                        return prevSid
                    end
                    return ''
                    """,
                    String.class);

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public Optional<UUID> saveAndReturnPreviousSession(
            UUID userId, UUID sessionId, String refreshToken, Duration ttl) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isActive(UUID userId, UUID sessionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<UUID> delete(UUID userId) {
        throw new UnsupportedOperationException();
    }

    private String sessionKey(UUID userId) {
        return KEY_PREFIX + userId + KEY_SUFFIX;
    }

    private Optional<UUID> parseUuidOrEmpty(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(raw));
    }
}
