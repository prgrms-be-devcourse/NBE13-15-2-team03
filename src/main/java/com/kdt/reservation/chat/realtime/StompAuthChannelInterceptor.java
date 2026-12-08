package com.kdt.reservation.chat.realtime;

import com.kdt.reservation.auth.AccessTokenRevocationStore;
import com.kdt.reservation.auth.TokenFailedException;
import com.kdt.reservation.auth.jwt.JwtProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * WebSocket(STOMP) 입구 검사 (#122)
 * - CONNECT  : Authorization 헤더의 access 토큰 검사 → 연결에 회원 정보 기록 (이후 이 연결은 그 회원)
 * - SUBSCRIBE: 내 채널(/user/queue/chat) 만 허용. 다른 주소는 거절
 * - SEND     : 거절. 메시지 보내기는 REST(POST /api/chat-rooms/{roomId}/messages)
 * 토큰은 연결할 때만 검사한다. 로그아웃하면 프론트가 연결을 끊는다
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    static final String CHAT_DESTINATION = "/user/queue/chat";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;
    private final AccessTokenRevocationStore revocationStore;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        // 연결 유지용 신호 등 명령이 없는 메시지는 그대로 통과
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> accessor.setUser(authenticate(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
            case SUBSCRIBE -> checkSubscribe(accessor);
            case SEND -> throw new MessagingException("메시지 보내기는 REST API 를 사용합니다.");
            default -> {
            }
        }
        return message;
    }

    // JwtAuthenticationFilter 와 같은 검사. 실패하면 예외 → 스프링이 클라이언트에 STOMP ERROR 를 보내고 연결을 끊는다
    private UsernamePasswordAuthenticationToken authenticate(String header) {
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw new MessagingException("인증이 필요합니다.");
        }
        try {
            Claims claims = jwtProvider.parseAccessToken(header.substring(BEARER_PREFIX.length()));
            Long userId = jwtProvider.getUserId(claims);
            String role = jwtProvider.getRole(claims);

            if (revocationStore.isRevoked(userId, jwtProvider.getIssuedAtEpochSecond(claims))) {
                throw new TokenFailedException();
            }
            // principal 이 회원번호(Long) 라서, 이 연결의 이름(getName)은 "5" 같은 회원번호 문자열이 된다
            // → 보낼 때 convertAndSendToUser("5", ...) 로 이 사람을 찾는다
            return UsernamePasswordAuthenticationToken.authenticated(
                    userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        } catch (TokenFailedException e) {
            throw new MessagingException("인증이 필요합니다.");
        }
    }

    // 내 채널만 구독 가능. 사용자 단위 채널이라 남의 방을 구독할 방법 자체가 없다 (설계 5번이 6번으로 해결된 이유)
    private void checkSubscribe(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new MessagingException("인증이 필요합니다.");
        }
        if (!CHAT_DESTINATION.equals(accessor.getDestination())) {
            throw new MessagingException("구독할 수 없는 주소입니다.");
        }
    }
}