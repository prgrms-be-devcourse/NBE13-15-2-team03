package com.kdt.reservation.hostblock.dto;

import com.kdt.reservation.hostblock.HostBlock;
import java.time.LocalDateTime;

// 차단 한 줄. 게스트는 회원 번호와 닉네임만
public record HostBlockResponse(
        Long blockId,
        Long guestId,
        String guestNickname,
        String reason,
        LocalDateTime createdAt
) {
    public static HostBlockResponse from(HostBlock block) {
        return new HostBlockResponse(
                block.getId(),
                block.getGuest().getId(),
                block.getGuest().getNickname(),
                block.getReason(),
                block.getCreated_at());
    }
}