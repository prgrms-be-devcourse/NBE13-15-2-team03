package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 사용 API: POST /api/chat-rooms/{roomId}/read (변경 전 이름: ChatReadRequest)
public record ReadChatRequest(
        @NotNull @Positive Long lastReadMessageId
) {
}