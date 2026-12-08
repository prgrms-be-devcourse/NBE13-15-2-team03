package com.kdt.reservation.auth;

import static org.assertj.core.api.Assertions.assertThat;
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
 * RefreshTokenStore 단위 테스트
 *
 * 진짜 Redis 대신 가짜(Mock)를 넣고, 정해진 키 이름("reservation:refresh:{회원번호}")과
 * TTL(refresh 수명)로 저장·조회·삭제하는지 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class RefreshTokenStoreTest {

    private static final long REFRESH_SECONDS = 1209600;   // 14일
    private static final String KEY = "reservation:refresh:36";

    @Mock
    private StringRedisTemplate redisTemplate;

    // opsForValue() 가 돌려주는 "문자열 저장용 메뉴"도 가짜로
    @Mock
    private ValueOperations<String, String> valueOperations;

    private RefreshTokenStore store;

    @BeforeEach
    void setUp() {
        store = new RefreshTokenStore(redisTemplate, REFRESH_SECONDS);
    }

    @Test
    @DisplayName("저장하면 회원번호로 만든 키에 토큰을 refresh 수명만큼 TTL 을 걸어 저장한다")
    void save() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        store.save(36L, "refresh-token");

        verify(valueOperations).set(KEY, "refresh-token", Duration.ofSeconds(REFRESH_SECONDS));
    }

    @Test
    @DisplayName("저장된 토큰과 같으면 true")
    void matches_same() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn("refresh-token");

        assertThat(store.matches(36L, "refresh-token")).isTrue();
    }

    @Test
    @DisplayName("저장된 토큰과 다르면 false (재발급에 이미 쓴 옛 토큰)")
    void matches_different() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn("new-token");

        assertThat(store.matches(36L, "old-token")).isFalse();
    }

    @Test
    @DisplayName("저장된 토큰이 없으면 false (로그아웃했거나 14일이 지나 Redis 가 지움)")
    void matches_missing() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(KEY)).willReturn(null);

        assertThat(store.matches(36L, "refresh-token")).isFalse();
    }

    @Test
    @DisplayName("삭제하면 그 회원의 키를 지운다")
    void delete() {
        store.delete(36L);

        verify(redisTemplate).delete(KEY);
    }
}