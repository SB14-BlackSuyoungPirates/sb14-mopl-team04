package com.sprint.mopl.auth.adapter.redis;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.support.RedisTestCleaner;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

@IntegrationTest
class RedisAuthSessionStoreTest {

    private static final Duration TTL = Duration.ofDays(7);
    private static final String REFRESH_TOKEN = "refresh-token-raw-value";

    @Autowired private RedisAuthSessionStore store;
    @Autowired private StringRedisTemplate stringRedisTemplate;
    @Autowired private RedisTestCleaner redisTestCleaner;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        redisTestCleaner.cleanAuthKeys();
    }

    @AfterEach
    void tearDown() {
        redisTestCleaner.cleanAuthKeys();
    }

    @Test
    @DisplayName("첫 저장은 이전 세션이 없고, 다시 저장하면 이전 세션 ID를 돌려주며 이전 세션은 비활성이 된다")
    void saveReturnsPreviousSessionAndReplacesIt() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertThat(store.saveAndReturnPreviousSession(userId, first, REFRESH_TOKEN, TTL)).isEmpty();
        assertThat(store.isActive(userId, first)).isTrue();

        assertThat(store.saveAndReturnPreviousSession(userId, second, REFRESH_TOKEN, TTL))
                .contains(first);
        assertThat(store.isActive(userId, first)).isFalse();
        assertThat(store.isActive(userId, second)).isTrue();
    }

    @Test
    @DisplayName("Redis에는 리프레시 토큰 원문 대신 해시가 저장되고 만료 시간이 걸린다")
    void storesRefreshHashWithTtl() {
        store.saveAndReturnPreviousSession(userId, UUID.randomUUID(), REFRESH_TOKEN, TTL);

        String key = "auth:session:{" + userId + "}";
        Map<Object, Object> stored = stringRedisTemplate.opsForHash().entries(key);
        Long ttlSeconds = stringRedisTemplate.getExpire(key);

        assertThat(stored.get("refreshHash")).isEqualTo(TokenHasher.sha256(REFRESH_TOKEN));
        assertThat(stored.values()).doesNotContain(REFRESH_TOKEN);
        assertThat(ttlSeconds).isPositive().isLessThanOrEqualTo(TTL.toSeconds());
    }

    @Test
    @DisplayName("삭제하면 지운 세션 ID를 돌려주고, 다시 삭제하면 비어 있으며 다른 사용자 세션은 남는다")
    void deleteReturnsDeletedSessionOnlyOnce() {
        UUID sessionId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID otherSessionId = UUID.randomUUID();
        store.saveAndReturnPreviousSession(userId, sessionId, REFRESH_TOKEN, TTL);
        store.saveAndReturnPreviousSession(otherUserId, otherSessionId, REFRESH_TOKEN, TTL);

        assertThat(store.delete(userId)).contains(sessionId);
        assertThat(store.delete(userId)).isEmpty();
        assertThat(store.isActive(userId, sessionId)).isFalse();
        assertThat(store.isActive(otherUserId, otherSessionId)).isTrue();
    }
}
