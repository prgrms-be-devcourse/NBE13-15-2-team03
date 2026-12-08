package com.kdt.reservation.room.dto;

// 사용 API: POST /api/accommodations/{id}/rooms (변경 전 이름: RoomCreateResponse)
// 객실 등록 응답 (명세 8.1)
public record CreateRoomResponse(Long roomId) {
}
