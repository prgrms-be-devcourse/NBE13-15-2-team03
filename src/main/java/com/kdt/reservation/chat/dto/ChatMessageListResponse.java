package com.kdt.reservation.chat.dto;

import java.util.List;

// messages: 항상 오래된 → 최신 순서
public record ChatMessageListResponse(
        List<ChatMessageResponse> messages,
        boolean hasNext
) {
}