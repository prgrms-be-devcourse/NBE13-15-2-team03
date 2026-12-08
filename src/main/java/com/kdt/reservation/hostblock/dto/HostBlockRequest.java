package com.kdt.reservation.hostblock.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 차단 요청. 사유는 선택 (호스트 본인만 보는 메모) */
public record HostBlockRequest(
        @NotNull Long guestId,
        @Size(max = 255) String reason
) {
}