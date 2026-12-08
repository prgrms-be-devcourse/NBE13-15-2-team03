package com.kdt.reservation.chat.dto;

/**
 * WebSocket 으로 밀어주는 모양
 * { "type": "MESSAGE", "roomId": 12, "data": { messageId, senderId, content, createdAt } }
 * data 는 REST 응답(ChatMessageResponse)과 같아서 프론트가 같은 코드로 그린다
 */
public record ChatPushMessage(
        String type,
        Long roomId,
        ChatMessageResponse data
) {
    public static final String TYPE_MESSAGE = "MESSAGE";

    public static ChatPushMessage message(Long roomId, ChatMessageResponse data) {
        return new ChatPushMessage(TYPE_MESSAGE, roomId, data);
    }
}