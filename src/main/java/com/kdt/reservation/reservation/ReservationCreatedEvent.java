package com.kdt.reservation.reservation;

// 예약이 생성됐음을 알리는 이벤트
public record ReservationCreatedEvent(Long reservationId) {
}
