package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 사용 API: POST /api/chat-rooms/{roomId}/messages (변경 전 이름: ChatMessageSendRequest)
// @NotBlank: null, "", "   "(공백만) 전부 거절
public record SendChatMessageRequest(
        @NotBlank @Size(max = 500) String content
) {
}