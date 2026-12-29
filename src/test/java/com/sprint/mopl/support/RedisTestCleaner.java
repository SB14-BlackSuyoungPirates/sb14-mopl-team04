package com.sprint.mopl.support;

import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisTestCleaner {

    private final StringRedisTemplate stringRedisTemplate;

    public void cleanAuthKeys() {
        Set<String> keys = stringRedisTemplate.keys("auth:*");
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }
}
