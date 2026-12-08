package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotNull;

// 사용 API: POST /api/chat-rooms (변경 전 이름: ChatRoomOpenRequest)
public record OpenChatRoomRequest(
        @NotNull Long accommodationId
) {
}