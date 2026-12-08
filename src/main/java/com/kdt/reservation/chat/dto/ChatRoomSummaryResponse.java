package com.kdt.reservation.chat.dto;

import com.kdt.reservation.chat.ChatRoom;

import java.time.LocalDateTime;

public record ChatRoomSummaryResponse(
        Long roomId,
        ChatAccommodationInfo accommodation,
        ChatCounterpartInfo counterpart,
        String lastMessage,
        LocalDateTime lastMessageAt,
        long unreadCount,
        boolean canSend
) {
    public static ChatRoomSummaryResponse of(ChatRoom room, Long userId, long unreadCount, boolean canSend) {
        return new ChatRoomSummaryResponse(
                room.getId(),
                ChatAccommodationInfo.of(room.getAccommodation()),
                ChatCounterpartInfo.of(room.counterpartOf(userId)),
                room.getLast_message_content(),
                room.getLast_message_at(),
                unreadCount,
                canSend
        );
    }
}