package com.kdt.reservation.chat.dto;

import com.kdt.reservation.chat.ChatRoom;

public record ChatRoomDetailResponse(
        Long roomId,
        ChatAccommodationInfo accommodation,
        ChatCounterpartInfo counterpart,
        Long myLastReadMessageId,
        Long counterpartLastReadMessageId,
        boolean canSend
) {
    public static ChatRoomDetailResponse of(ChatRoom room, Long userId, boolean canSend) {
        return new ChatRoomDetailResponse(
                room.getId(),
                ChatAccommodationInfo.of(room.getAccommodation()),
                ChatCounterpartInfo.of(room.counterpartOf(userId)),
                room.lastReadIdOf(userId),
                room.counterpartLastReadIdOf(userId),
                canSend
        );
    }
}