package com.kdt.reservation.auth;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 로그인 실패 횟수 제한 (비밀번호 대입 공격 방지)
 *
 * 같은 아이디로 10분 안에 5번 틀리면 10분 동안 잠근다.
 * - 실패 횟수: key "reservation:login-fail:{아이디}", 첫 실패 때 TTL 10분을 건다 (10분 지나면 횟수도 자동 초기화)
 * - 잠금:     key "reservation:login-lock:{아이디}", TTL 10분 (10분 지나면 Redis 가 지워서 자동 해제)
 *
 * 아이디 기준이라 "없는 아이디"도 똑같이 센다 → 잠기는지 여부로 아이디 존재를 알아낼 수 없게
 */
@Component
public class LoginAttemptStore {

    private static final String FAIL_KEY_PREFIX = "reservation:login-fail:";
    private static final String LOCK_KEY_PREFIX = "reservation:login-lock:";

    private final StringRedisTemplate redisTemplate;
    private final int maxFailures;
    private final Duration lockDuration;

    public LoginAttemptStore(StringRedisTemplate redisTemplate,
                             @Value("${kdt.login.max-failures:5}") int maxFailures,
                             @Value("${kdt.login.lock-seconds:600}") long lockSeconds) {
        this.redisTemplate = redisTemplate;
        this.maxFailures = maxFailures;
        this.lockDuration = Duration.ofSeconds(lockSeconds);
    }

    /** 잠겨 있는지. 잠금 키가 있으면 잠김 */
    public boolean isLocked(String loginId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(lockKey(loginId)));
    }

    /**
     * 실패 기록. 5번째 실패면 잠금을 걸고 횟수는 지운다
     * increment: Redis 의 INCR. 키가 없으면 0 에서 시작해 1 이 되고, 여러 요청이 동시에 와도 정확히 센다
     */
    public void recordFailure(String loginId) {
        String failKey = failKey(loginId);
        Long count = redisTemplate.opsForValue().increment(failKey);

        if (count == null) {
            return;
        }
        if (count == 1) {
            // 첫 실패에만 시간 창(10분)을 건다. 매번 걸면 계속 늘어나서 영영 초기화가 안 됨
            redisTemplate.expire(failKey, lockDuration);
        }
        if (count >= maxFailures) {
            redisTemplate.opsForValue().set(lockKey(loginId), "locked", lockDuration);
            redisTemplate.delete(failKey);
        }
    }

    /** 로그인 성공 시: 실패 횟수 초기화 */
    public void reset(String loginId) {
        redisTemplate.delete(failKey(loginId));
    }

    private String failKey(String loginId) {
        return FAIL_KEY_PREFIX + loginId;
    }

    private String lockKey(String loginId) {
        return LOCK_KEY_PREFIX + loginId;
    }
}