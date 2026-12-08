package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.payment.PaymentCompletedEvent;
import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationCreatedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

// DelayedJobEventListener 테스트 (이벤트를 받아 지연 작업 예약)
@ExtendWith(MockitoExtension.class)
class DelayedJobEventListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-04T03:00:00Z");

    @Mock
    private DelayedJobScheduler delayedJobScheduler;

    @Mock
    private PointEarnPolicy pointEarnPolicy;

    @Mock
    private Clock clock;

    @InjectMocks
    private DelayedJobEventListener delayedJobEventListener;

    @Test
    @DisplayName("결제 완료 이벤트를 받으면 정책이 계산한 적립 시각으로 적립 작업을 예약한다")
    void onPaymentCompleted_schedulesPointEarn() {
        LocalDate checkoutDate = LocalDate.of(2026, 12, 26);
        Instant earnAt = Instant.parse("2026-12-27T02:00:00Z");
        given(pointEarnPolicy.earnAt(checkoutDate)).willReturn(earnAt);

        delayedJobEventListener.onPaymentCompleted(new PaymentCompletedEvent(501L, checkoutDate));

        then(delayedJobScheduler).should().schedule(JobType.POINT_EARN, 501L, earnAt);
        then(delayedJobScheduler).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("예약 생성 이벤트를 받으면 결제 기한 시각으로 만료 작업을 예약한다")
    void onReservationCreated_schedulesExpire() {
        given(clock.instant()).willReturn(NOW);

        delayedJobEventListener.onReservationCreated(new ReservationCreatedEvent(501L));

        then(delayedJobScheduler).should()
                .schedule(JobType.RESERVATION_EXPIRE, 501L, NOW.plus(Reservation.PAYMENT_TIMEOUT));
        then(delayedJobScheduler).shouldHaveNoMoreInteractions();
    }
}
