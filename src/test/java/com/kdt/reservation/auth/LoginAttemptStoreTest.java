package com.kdt.reservation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/**
 * 로그인 실패 횟수 저장소 단위 테스트 (Redis 는 가짜)
 */
@ExtendWith(MockitoExtension.class)
class LoginAttemptStoreTest {

    private static final String FAIL_KEY = "reservation:login-fail:guest01";
    private static final String LOCK_KEY = "reservation:login-lock:guest01";
    private static final Duration TEN_MINUTES = Duration.ofSeconds(600);

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private LoginAttemptStore store;

    @BeforeEach
    void setUp() {
        store = new LoginAttemptStore(redisTemplate, 5, 600);
    }

    @Test
    @DisplayName("잠금 키가 있으면 잠긴 상태")
    void isLocked() {
        given(redisTemplate.hasKey(LOCK_KEY)).willReturn(true);

        assertThat(store.isLocked("guest01")).isTrue();
    }

    @Test
    @DisplayName("잠금 키가 없으면 잠기지 않은 상태")
    void notLocked() {
        given(redisTemplate.hasKey(LOCK_KEY)).willReturn(false);

        assertThat(store.isLocked("guest01")).isFalse();
    }

    @Test
    @DisplayName("첫 실패면 횟수를 1로 만들고 10분 시간 창을 건다")
    void firstFailure() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.increment(FAIL_KEY)).willReturn(1L);

        store.recordFailure("guest01");

        verify(redisTemplate).expire(FAIL_KEY, TEN_MINUTES);
        verify(valueOperations, never()).set(anyString(), anyString(), org.mockito.ArgumentMatchers.any(Duration.class));
    }

    @Test
    @DisplayName("5번째 실패면 10분 잠금을 걸고 실패 횟수는 지운다")
    void fifthFailure_locks() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.increment(FAIL_KEY)).willReturn(5L);

        store.recordFailure("guest01");

        verify(valueOperations).set(LOCK_KEY, "locked", TEN_MINUTES);
        verify(redisTemplate).delete(FAIL_KEY);
    }

    @Test
    @DisplayName("성공하면 실패 횟수를 지운다")
    void reset() {
        store.reset("guest01");

        verify(redisTemplate).delete(FAIL_KEY);
    }
}