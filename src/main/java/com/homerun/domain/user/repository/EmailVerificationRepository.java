package com.homerun.domain.user.repository;

import com.homerun.domain.user.entity.VerificationPurpose;
import com.homerun.global.util.SecureTokens;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

/** 인증번호, 재전송 대기, 인증 토큰을 Redis에 둔다. 용도가 다르면 서로 영향을 주지 않는다. */
@Repository
public class EmailVerificationRepository {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final Duration SEND_COUNT_VALIDITY = Duration.ofHours(24);
    private static final Duration TOKEN_VALIDITY = Duration.ofMinutes(30);

    // 번호와 시도 횟수를 한 번에 바꾼다. 따로 바꾸면 그 사이에 이전 번호가 다시 통과할 수 있다
    private static final RedisScript<Long> SAVE_CODE = RedisScript.of("""
            redis.call('DEL', KEYS[1])
            redis.call('HSET', KEYS[1], 'code', ARGV[1], 'attempts', 0)
            return redis.call('EXPIRE', KEYS[1], ARGV[2])
            """, Long.class);

    // 비교와 삭제를 한 번에 한다. 따로 하면 그 사이에 재전송된 새 번호를 지울 수 있다
    private static final RedisScript<String> CONSUME_CODE = RedisScript.of("""
            local code = redis.call('HGET', KEYS[1], 'code')
            if not code or redis.call('HINCRBY', KEYS[1], 'attempts', 1) > tonumber(ARGV[2]) then
                return 'EXPIRED'
            end
            if code ~= ARGV[1] then
                return 'MISMATCHED'
            end
            redis.call('DEL', KEYS[1])
            return 'MATCHED'
            """, String.class);

    public enum CodeResult {
        MATCHED, MISMATCHED, EXPIRED
    }

    private final StringRedisTemplate redisTemplate;
    private final SecretKeySpec codeKey;

    public EmailVerificationRepository(
            StringRedisTemplate redisTemplate, @Value("${auth.jwt-secret}") String secret) {
        this.redisTemplate = redisTemplate;
        this.codeKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** 대기 중이면 false */
    public boolean startCooldown(VerificationPurpose purpose, String email) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key("cooldown", purpose, email), "", RESEND_COOLDOWN));
    }

    public long getCooldownSeconds(VerificationPurpose purpose, String email) {
        return Math.max(1, redisTemplate.getExpire(key("cooldown", purpose, email)));
    }

    public void cancelCooldown(VerificationPurpose purpose, String email) {
        redisTemplate.delete(key("cooldown", purpose, email));
    }

    public int getSendCount(VerificationPurpose purpose, String email) {
        String count = redisTemplate.opsForValue().get(key("sends", purpose, email));
        return count == null ? 0 : Integer.parseInt(count);
    }

    /** 마지막 발송에서 24시간이 지나면 0으로 돌아간다. */
    public void increaseSendCount(VerificationPurpose purpose, String email) {
        String key = key("sends", purpose, email);
        redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, SEND_COUNT_VALIDITY);
    }

    public long getSendCountResetSeconds(VerificationPurpose purpose, String email) {
        return Math.max(1, redisTemplate.getExpire(key("sends", purpose, email)));
    }

    public void resetSendCount(VerificationPurpose purpose, String email) {
        redisTemplate.delete(key("sends", purpose, email));
    }

    public void saveCode(VerificationPurpose purpose, String email, String code) {
        String key = key("code", purpose, email);
        redisTemplate.execute(SAVE_CODE, List.of(key), hmac(key, code), String.valueOf(CODE_VALIDITY.toSeconds()));
    }

    /** 번호가 맞으면 지운다. 없거나 maxAttempts번 넘게 시도했으면 EXPIRED */
    public CodeResult consumeCode(VerificationPurpose purpose, String email, String code, int maxAttempts) {
        String key = key("code", purpose, email);
        return CodeResult.valueOf(redisTemplate.execute(
                CONSUME_CODE, List.of(key), hmac(key, code), String.valueOf(maxAttempts)));
    }

    public String createToken(VerificationPurpose purpose, String email) {
        String token = SecureTokens.generate();
        redisTemplate.opsForValue().set(tokenKey(purpose, token), email, TOKEN_VALIDITY);
        return token;
    }

    public Optional<String> findEmailByToken(VerificationPurpose purpose, String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(tokenKey(purpose, token)));
    }

    public void deleteToken(VerificationPurpose purpose, String token) {
        redisTemplate.delete(tokenKey(purpose, token));
    }

    /** 6자리 번호는 단순 해시로는 금방 찾아낼 수 있어 서버 비밀키를 섞는다. */
    private String hmac(String key, String code) {
        try {
            Mac mac = Mac.getInstance(codeKey.getAlgorithm());
            mac.init(codeKey);
            return HexFormat.of().formatHex(mac.doFinal((key + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private String tokenKey(VerificationPurpose purpose, String token) {
        return key("token", purpose, SecureTokens.hash(token));
    }

    private String key(String type, VerificationPurpose purpose, String value) {
        return "email-verification:" + type + ":" + purpose + ":" + value;
    }
}
