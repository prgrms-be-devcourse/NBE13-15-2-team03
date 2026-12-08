package com.kdt.reservation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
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
 * 취소 시각 저장소 단위 테스트 (Redis 는 가짜)
 */
@ExtendWith(MockitoExtension.class)
class AccessTokenRevocationStoreTest {

    private static final long ACCESS_SECONDS = 1800;   // 30분
    private static final String KEY = "reservation:revoked-before:36";

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private AccessTokenRevocationStore store;

    @BeforeEach
    void setUp() {
        store = new AccessTokenRevocationStore(redisTemplate, ACCESS_SECONDS);
    }

    @Test
    @DisplayName("취소하면 회원번호 키에 지금 시각을 access 수명만큼 TTL 을 걸어 저장한다")
    void revokeAll() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        store.revokeAll(36L);

        // 값(지금 시각)은 실행 순간마다 달라서 "아무 문자열"로 검사
        verify(valueOperations).set(eq(KEY), anyString(), eq(Duration.ofSeconds(ACCESS_SECONDS)));
    }

    @Test
    @DisplayName("취소 기록이 없으면 취소되지 않은 토큰")
    void notRevoked_noRecord() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn(null);

        assertThat(store.isRevoked(36L, 1000L)).isFalse();
    }

    @Test
    @DisplayName("취소 시각보다 먼저 발급된 토큰은 취소된 토큰")
    void revoked_issuedBefore() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn("2000");

        assertThat(store.isRevoked(36L, 1999L)).isTrue();
    }

    @Test
    @DisplayName("취소 시각과 같거나 뒤에 발급된 토큰(다시 로그인)은 통과")
    void notRevoked_issuedAfter() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn("2000");

        assertThat(store.isRevoked(36L, 2000L)).isFalse();
        assertThat(store.isRevoked(36L, 2001L)).isFalse();
    }
}