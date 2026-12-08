package com.kdt.reservation.chat.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;

/**
 * 채팅 실시간 알림 설정 (#122)
 * - 연결 주소: /ws (SockJS 없음)
 * - 브로커: 스프링 내장(simple broker). 서버 메모리에서 구독자에게 나눠 준다
 *  -> 서버가 여러 대가 되면 다른 서버의 구독자에게는 안 간다. 그때가 되면 Redis Pub/Sub 으로 확장
 * - 구독 주소: /user/queue/chat (사용자 단위. 내 모든 대화방의 새 메시지)
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor stompAuthChannelInterceptor;
    private final Environment environment;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // REST 의 CORS 와 같은 허용 주소만 연결 가능
        registry.addEndpoint("/ws").setAllowedOrigins(allowedOrigins());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 내장 브로커가 맡을 주소. 사용자 채널(/user/queue/chat)은 내부적으로 /queue/... 로 바뀌어 여기서 처리된다
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
        // 클라이언트 → 서버 보내기는 쓰지 않지만(SEND 거절), 표준 설정이라 둔다
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // 들어오는 모든 STOMP 메시지가 이 검사를 먼저 거친다
        registration.interceptors(stompAuthChannelInterceptor);
    }

    // CORS 설정(kdt.cors.allowed-origins)을 그대로 읽는다. yaml 목록이든 쉼표로 쓴 문자열이든 읽히도록 Binder 를 쓴다
    private String[] allowedOrigins() {
        return Binder.get(environment)
                .bind("kdt.cors.allowed-origins", Bindable.listOf(String.class))
                .orElse(List.of())
                .toArray(String[]::new);
    }
}