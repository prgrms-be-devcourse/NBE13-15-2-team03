package com.kdt.reservation.accommodation.dto;

import java.util.List;

// 사용 API: GET /api/accommodations/{id}/reserved-dates (변경 전 이름: RoomList)
public record ReservedRoom(
        Long roomId,
        String name,
        List<ReservedRange> reservedRanges
) {
}
