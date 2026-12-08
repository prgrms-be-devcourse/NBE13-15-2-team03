package com.kdt.reservation.auth;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Refresh 토큰 저장소 (api-spec 0-1 3번: 사용자당 1개)
 *
 * 서버 메모리(ConcurrentHashMap) → Redis 로 옮겼다.
 * - 서버를 재시작해도 저장된 토큰이 남아서, 다시 로그인하지 않아도 재발급된다
 * - 서버를 여러 대 띄워도 모두 같은 Redis 를 봐서, 어느 서버로 재발급 요청이 가도 확인된다
 *
 * 저장 모양: key = "reservation:refresh:{회원번호}", value = refresh 토큰 문자열
 * 바깥에서 쓰는 메서드(save, matches, delete)는 이전과 같아서 AuthService, UserService 는 고치지 않는다
 */
@Component
public class RefreshTokenStore {

    // 다른 용도의 키와 섞이지 않게 앞에 붙이는 이름 (프로젝트:용도:)
    private static final String KEY_PREFIX = "reservation:refresh:";

    // 문자열 key·value 를 다루는 스프링 기본 도구 (Redis 의존성을 넣으면 자동으로 만들어진다)
    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public RefreshTokenStore(StringRedisTemplate redisTemplate,
                             @Value("${kdt.jwt.refresh-seconds}") long refreshSeconds) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(refreshSeconds);
    }

    /**
     * 저장. 같은 회원이면 덮어쓴다 (사용자당 1개)
     * TTL(유효 시간)을 refresh 토큰 수명(14일)과 같게 줘서, 만료된 토큰은 Redis 가 알아서 지운다
     * redisTemplate는 다양한 redis 타입들(자료형)이 정해지고 그거에맞게
     * opsFor (Value, Hash, List, Set ..) 은 맞는 하위메소드를 사용하게 해주는 것
     */
    public void save(Long userId, String refreshToken) {
        redisTemplate.opsForValue().set(key(userId), refreshToken, ttl);
    }

    /** 재발급 때: 들고 온 토큰이 저장된 것과 같은지. 저장된 게 없으면(로그아웃, 만료) false */
    public boolean matches(Long userId, String refreshToken) {
        String saved = redisTemplate.opsForValue().get(key(userId));
        return refreshToken.equals(saved);
    }

    /** 로그아웃·비밀번호 변경·탈퇴 때 */
    public void delete(Long userId) {
        redisTemplate.delete(key(userId));
    }

    private String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}