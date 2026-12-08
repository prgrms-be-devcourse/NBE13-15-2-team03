package com.kdt.reservation.chat.dto;

import com.kdt.reservation.chat.ChatMessage;

import java.time.LocalDateTime;

public record ChatMessageResponse(
        Long messageId,
        Long senderId,
        String content,
        LocalDateTime createdAt
) {
    // sender 는 LAZY 지만 getId() 는 DB 조회 없이 꺼내진다 (프록시가 id 는 이미 알고 있음)
    public static ChatMessageResponse of(ChatMessage message) {
        return new ChatMessageResponse(
                message.getId(),
                message.getSender().getId(),
                message.getContent(),
                message.getCreated_at()
        );
    }
}