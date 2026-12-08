package com.kdt.reservation.chat.dto;

import com.kdt.reservation.user.Users;

public record ChatCounterpartInfo(
        Long userId,
        String nickname
) {
    private static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    public static ChatCounterpartInfo of(Users user) {
        String nickname = user.isDeleted() ? WITHDRAWN_NICKNAME : user.getNickname();
        return new ChatCounterpartInfo(user.getId(), nickname);
    }
}