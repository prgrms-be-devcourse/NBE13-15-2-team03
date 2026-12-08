package com.kdt.reservation.chat.realtime;

import com.kdt.reservation.auth.AccessTokenRevocationStore;
import com.kdt.reservation.auth.TokenFailedException;
import com.kdt.reservation.auth.jwt.JwtProvider;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    @Mock
    private JwtProvider jwtProvider;
    @Mock
    private AccessTokenRevocationStore revocationStore;
    @Mock
    private Claims claims;

    @InjectMocks
    private StompAuthChannelInterceptor interceptor;

    // STOMP 메시지 하나 만들기. setLeaveMutable 로 두어야 인터셉터가 넣은 user 를 테스트에서 다시 꺼낼 수 있다
    private Message<byte[]> stomp(StompCommand command, Consumer<StompHeaderAccessor> setup) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        setup.accept(accessor);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private UsernamePasswordAuthenticationToken loggedIn(Long userId) {
        return UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
    }

    @Test
    @DisplayName("CONNECT: 올바른 토큰이면 이 연결의 사용자를 회원번호로 기록한다")
    void connect_validToken() {
        given(jwtProvider.parseAccessToken("good")).willReturn(claims);
        given(jwtProvider.getUserId(claims)).willReturn(5L);
        given(jwtProvider.getRole(claims)).willReturn("GUEST");
        given(jwtProvider.getIssuedAtEpochSecond(claims)).willReturn(1000L);
        given(revocationStore.isRevoked(5L, 1000L)).willReturn(false);

        Message<byte[]> message = stomp(StompCommand.CONNECT,
                accessor -> accessor.addNativeHeader("Authorization", "Bearer good"));
        interceptor.preSend(message, null);

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        assertThat(accessor.getUser().getName()).isEqualTo("5");
    }

    @Test
    @DisplayName("CONNECT: 토큰이 없으면 거절")
    void connect_noToken() {
        Message<byte[]> message = stomp(StompCommand.CONNECT, accessor -> { });

        assertThatThrownBy(() -> interceptor.preSend(message, null)).isInstanceOf(MessagingException.class);
    }

    @Test
    @DisplayName("CONNECT: 가짜·만료 토큰이면 거절")
    void connect_invalidToken() {
        given(jwtProvider.parseAccessToken("bad")).willThrow(new TokenFailedException());

        Message<byte[]> message = stomp(StompCommand.CONNECT,
                accessor -> accessor.addNativeHeader("Authorization", "Bearer bad"));

        assertThatThrownBy(() -> interceptor.preSend(message, null)).isInstanceOf(MessagingException.class);
    }

    @Test
    @DisplayName("CONNECT: 로그아웃 등으로 취소된 토큰이면 거절")
    void connect_revokedToken() {
        given(jwtProvider.parseAccessToken("old")).willReturn(claims);
        given(jwtProvider.getUserId(claims)).willReturn(5L);
        given(jwtProvider.getRole(claims)).willReturn("GUEST");
        given(jwtProvider.getIssuedAtEpochSecond(claims)).willReturn(1000L);
        given(revocationStore.isRevoked(5L, 1000L)).willReturn(true);

        Message<byte[]> message = stomp(StompCommand.CONNECT,
                accessor -> accessor.addNativeHeader("Authorization", "Bearer old"));

        assertThatThrownBy(() -> interceptor.preSend(message, null)).isInstanceOf(MessagingException.class);
    }

    @Test
    @DisplayName("SUBSCRIBE: 내 채널(/user/queue/chat)은 허용")
    void subscribe_chatDestination() {
        Message<byte[]> message = stomp(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setUser(loggedIn(5L));
            accessor.setDestination("/user/queue/chat");
        });

        assertThatCode(() -> interceptor.preSend(message, null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("SUBSCRIBE: 다른 주소는 거절")
    void subscribe_otherDestination() {
        Message<byte[]> message = stomp(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setUser(loggedIn(5L));
            accessor.setDestination("/queue/chat-user1234");
        });

        assertThatThrownBy(() -> interceptor.preSend(message, null)).isInstanceOf(MessagingException.class);
    }

    @Test
    @DisplayName("SEND: 보내기는 REST 라서 거절")
    void send_rejected() {
        Message<byte[]> message = stomp(StompCommand.SEND, accessor -> {
            accessor.setUser(loggedIn(5L));
            accessor.setDestination("/app/anything");
        });

        assertThatThrownBy(() -> interceptor.preSend(message, null)).isInstanceOf(MessagingException.class);
    }
}