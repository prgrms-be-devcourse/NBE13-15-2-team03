package com.kdt.reservation.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class AccessTokenRevocationStore {

    private static final String KEY_PREFIX = "reservation:revoked-before:";
    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public AccessTokenRevocationStore(StringRedisTemplate redisTemplate,
                                      @Value("${kdt.jwt.access-seconds}") long accessSecond) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(accessSecond);
    }

    // 로그아웃 비밀번호 변경 탈퇴 시 지금 이전에 발급된 access 토큰을 전부 무효
    public void revokeAll(long userId){
        String now = String.valueOf(Instant.now().getEpochSecond());
        redisTemplate.opsForValue().set(key(userId), now, ttl);
    }

    /**
     * 필터에서 매 요청: 이 토큰이 취소된 것인지
     * @param issuedAtEpochSecond 토큰 발급 시각 (초 단위)
     * @return 취소 기록이 있고, 토큰이 그보다 먼저 발급됐으면 true
     */
    public boolean isRevoked(Long userId, long issuedAtEpochSecond) {
        String revokedBefore = redisTemplate.opsForValue().get(key(userId));
        if (revokedBefore == null) {
            return false;   // 대부분의 요청은 여기서 끝 (취소한 적 없음)
        }
        // 같은 초에 다시 로그인한 새 토큰은 통과시키려고 "<" (같으면 통과)
        return issuedAtEpochSecond < Long.parseLong(revokedBefore);
    }

    private String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
