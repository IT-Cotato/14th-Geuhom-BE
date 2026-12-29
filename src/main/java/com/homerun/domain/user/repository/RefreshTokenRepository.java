package com.homerun.domain.user.repository;

import com.homerun.global.util.SecureTokens;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.ExpirationOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.types.Expiration;
import org.springframework.stereotype.Repository;

/** 기기마다 토큰 하나를 Redis에 저장한다. 유출에 대비해 원문 대신 해시를 키로 쓴다. */
@Repository
public class RefreshTokenRepository {

    // 재발급 응답을 받지 못한 앱이 이전 토큰으로 다시 시도할 수 있는 시간
    private static final Duration REUSE_GRACE = Duration.ofMinutes(1);

    private final StringRedisTemplate redisTemplate;
    private final Duration validity;

    public RefreshTokenRepository(
            StringRedisTemplate redisTemplate, @Value("${auth.refresh-token-validity}") Duration validity) {
        this.redisTemplate = redisTemplate;
        this.validity = validity;
    }

    public String create(Long userId) {
        String token = SecureTokens.generate();
        redisTemplate.opsForValue().set(key(token), userId.toString(), validity);
        return token;
    }

    public Optional<Long> findUserId(String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key(token))).map(Long::valueOf);
    }

    public void expireSoon(String token) {
        // lt: 유예 중에 다시 재발급해도 유예 시간이 늘어나지 않는다
        redisTemplate.expire(key(token), Expiration.from(REUSE_GRACE), ExpirationOptions.builder().lt().build());
    }

    public void delete(String token) {
        redisTemplate.delete(key(token));
    }

    private String key(String token) {
        return "refresh-token:" + SecureTokens.hash(token);
    }
}
