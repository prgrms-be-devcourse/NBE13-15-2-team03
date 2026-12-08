package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.payment.PaymentCompletedEvent;
import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;

// 도메인 이벤트를 받아 트랜잭션 커밋 후 지연 작업을 예약한다
@Component
@RequiredArgsConstructor
public class DelayedJobEventListener {
    private final DelayedJobScheduler delayedJobScheduler;
    private final PointEarnPolicy pointEarnPolicy;
    private final Clock clock;

    // 결제가 완료되면 체크아웃 다음날 적립 시각에 포인트 적립 작업을 예약한다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        this.delayedJobScheduler.schedule(JobType.POINT_EARN, event.reservationId(), pointEarnPolicy.earnAt(event.checkoutDate()));
    }

    // 예약이 생성되면 결제 기한이 끝나는 시각에 예약 만료 작업을 예약한다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationCreated(ReservationCreatedEvent event) {
        this.delayedJobScheduler.schedule(JobType.RESERVATION_EXPIRE, event.reservationId(), Instant.now(this.clock).plus(Reservation.PAYMENT_TIMEOUT));
    }
}
