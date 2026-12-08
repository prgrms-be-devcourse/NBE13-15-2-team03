package com.kdt.reservation.chat.realtime;

import com.kdt.reservation.chat.dto.ChatMessageResponse;
import com.kdt.reservation.chat.dto.ChatPushMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

import java.time.LocalDateTime;

import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatMessagePushListenerTest {

    @Mock
    private SimpMessageSendingOperations messagingTemplate;

    @InjectMocks
    private ChatMessagePushListener listener;

    private final ChatMessageResponse message =
            new ChatMessageResponse(120L, 5L, "주차 가능한가요?", LocalDateTime.of(2026, 12, 4, 15, 0));
    private final ChatMessageSentEvent event = new ChatMessageSentEvent(12L, 5L, 35L, message);
    private final ChatPushMessage payload = ChatPushMessage.message(12L, message);

    @Test
    @DisplayName("게스트와 호스트 각자의 채널로 type·roomId 를 붙여 보낸다")
    void push_toBoth() {
        listener.push(event);

        verify(messagingTemplate).convertAndSendToUser("5", "/queue/chat", payload);
        verify(messagingTemplate).convertAndSendToUser("35", "/queue/chat", payload);
    }

    @Test
    @DisplayName("한 사람에게 보내다 실패해도 다른 사람에게는 보낸다")
    void push_oneFails() {
        willThrow(new MessageDeliveryException("끊김"))
                .given(messagingTemplate).convertAndSendToUser("5", "/queue/chat", payload);

        listener.push(event);

        verify(messagingTemplate).convertAndSendToUser("35", "/queue/chat", payload);
    }
}