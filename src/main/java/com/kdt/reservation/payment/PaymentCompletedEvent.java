package com.kdt.reservation.payment;

import java.time.LocalDate;

// 결제가 완료돼 예약이 확정됐음을 알리는 이벤트
public record PaymentCompletedEvent(Long reservationId, LocalDate checkoutDate) {
}
