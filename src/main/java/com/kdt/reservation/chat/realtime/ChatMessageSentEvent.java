package com.kdt.reservation.chat.realtime;

import com.kdt.reservation.chat.dto.ChatMessageResponse;

/**
 * "메시지가 저장됐다" 는 사실. ChatService 가 발행하고 ChatMessagePushListener 가 커밋 후에 받는다
 * 받을 사람(게스트, 호스트)을 같이 담아서, 리스너가 DB 를 다시 조회하지 않게 한다
 */
public record ChatMessageSentEvent(
        Long roomId,
        Long guestId,
        Long hostId,
        ChatMessageResponse message
) {
}