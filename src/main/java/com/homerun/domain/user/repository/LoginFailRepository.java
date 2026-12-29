package com.homerun.domain.user.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LoginFailRepository {

    private final StringRedisTemplate redisTemplate;

    public long increase(Long userId) {
        return redisTemplate.opsForValue().increment(key(userId));
    }

    public void reset(Long userId) {
        redisTemplate.delete(key(userId));
    }

    private String key(Long userId) {
        return "login-fail:" + userId;
    }
}
