package com.kdt.reservation.chat.realtime;

import com.kdt.reservation.chat.dto.ChatPushMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * 메시지 저장이 "커밋된 뒤에만" 대화방 두 사람에게 보낸다
 * 커밋 전에 보내면: 롤백됐는데 상대 화면엔 뜨거나, 상대가 바로 조회했을 때 아직 DB 에 없을 수 있다
 * 롤백되면 이 메서드는 아예 불리지 않는다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessagePushListener {

    static final String USER_DESTINATION = "/queue/chat";   // 클라이언트는 /user/queue/chat 으로 구독

    private final SimpMessageSendingOperations messagingTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void push(ChatMessageSentEvent event) {
        ChatPushMessage payload = ChatPushMessage.message(event.roomId(), event.message());

        // 보낸 사람 포함 두 사람 모두에게 보낸 사람 화면은 messageId 로 중복을 거른다
        // 연결이 없는 사람에게 보내면 그냥 아무 일도 안 일어난다 (나중에 REST 로 받음)
        for (Long userId : List.of(event.guestId(), event.hostId())) {
            try {
                messagingTemplate.convertAndSendToUser(String.valueOf(userId), USER_DESTINATION, payload);
            } catch (MessagingException e) {
                // 전송 실패해도 메시지는 이미 저장됐다. 상대는 다음 조회(after)로 받는다
                log.warn("채팅 실시간 전송 실패 roomId={}, userId={}", event.roomId(), userId, e);
            }
        }
    }
}