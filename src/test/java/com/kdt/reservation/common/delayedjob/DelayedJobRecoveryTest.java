package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

// DelayedJobRecovery 테스트 (유실된 만료·적립 작업 보정)
@ExtendWith(MockitoExtension.class)
class DelayedJobRecoveryTest {

    private static final Instant NOW = Instant.parse("2026-12-03T16:00:00Z");
    private static final LocalDate TODAY_IN_SEOUL = LocalDate.of(2026, 12, 4);

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private DelayedJobScheduler delayedJobScheduler;

    @Mock
    private PointEarnPolicy pointEarnPolicy;

    private DelayedJobRecovery delayedJobRecovery;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
        delayedJobRecovery = new DelayedJobRecovery(reservationRepository, delayedJobScheduler, pointEarnPolicy, clock);
    }

    @Test
    @DisplayName("결제 기한이 지난 PENDING 예약마다 만료 작업을 지금 시각으로 예약한다")
    void recoverExpiredReservations_schedulesExpiredPending() {
        given(reservationRepository.findExpiredPendingIds(any())).willReturn(List.of(501L, 502L));

        delayedJobRecovery.recoverExpiredReservations();

        then(delayedJobScheduler).should().schedule(JobType.RESERVATION_EXPIRE, 501L, NOW);
        then(delayedJobScheduler).should().schedule(JobType.RESERVATION_EXPIRE, 502L, NOW);
        then(delayedJobScheduler).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("결제 기한이 지난 PENDING 예약이 없으면 아무것도 예약하지 않는다")
    void recoverExpiredReservations_nothingToSchedule() {
        given(reservationRepository.findExpiredPendingIds(any())).willReturn(List.of());

        delayedJobRecovery.recoverExpiredReservations();

        then(delayedJobScheduler).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("만료 대상은 JVM 기본 시간대의 현재 시각에서 결제 기한을 뺀 시각 이전으로 조회한다")
    void recoverExpiredReservations_thresholdIsPaymentTimeoutAgo() {
        LocalDateTime before = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);

        delayedJobRecovery.recoverExpiredReservations();

        LocalDateTime after = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);
        ArgumentCaptor<LocalDateTime> threshold = ArgumentCaptor.forClass(LocalDateTime.class);
        then(reservationRepository).should().findExpiredPendingIds(threshold.capture());
        assertThat(threshold.getValue()).isBetween(before, after);
    }

    @Test
    @DisplayName("만료 보정은 적립 대상을 조회하지 않는다")
    void recoverExpiredReservations_doesNotQueryPointEarnTargets() {
        delayedJobRecovery.recoverExpiredReservations();

        then(reservationRepository).should().findExpiredPendingIds(any());
        then(reservationRepository).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("적립이 누락된 예약마다 각자의 적립 시각으로 적립 작업을 예약한다")
    void recoverPointEarn_schedulesTargets() {
        Reservation first = reservation(601L, LocalDate.of(2026, 12, 1));
        Reservation second = reservation(602L, LocalDate.of(2026, 12, 3));
        Instant firstEarnAt = Instant.parse("2026-12-02T02:00:00Z");
        Instant secondEarnAt = Instant.parse("2026-12-04T02:00:00Z");
        given(reservationRepository.findPointEarnTargets(any())).willReturn(List.of(first, second));
        given(pointEarnPolicy.earnAt(LocalDate.of(2026, 12, 1))).willReturn(firstEarnAt);
        given(pointEarnPolicy.earnAt(LocalDate.of(2026, 12, 3))).willReturn(secondEarnAt);

        delayedJobRecovery.recoverPointEarn();

        then(delayedJobScheduler).should().schedule(JobType.POINT_EARN, 601L, firstEarnAt);
        then(delayedJobScheduler).should().schedule(JobType.POINT_EARN, 602L, secondEarnAt);
        then(delayedJobScheduler).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("적립이 누락된 예약이 없으면 아무것도 예약하지 않는다")
    void recoverPointEarn_nothingToSchedule() {
        given(reservationRepository.findPointEarnTargets(any())).willReturn(List.of());

        delayedJobRecovery.recoverPointEarn();

        then(delayedJobScheduler).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("적립 보정은 한국 날짜의 오늘을 기준으로 적립 대상만 조회한다")
    void recoverPointEarn_queriesTargetsBySeoulToday() {
        delayedJobRecovery.recoverPointEarn();

        then(reservationRepository).should().findPointEarnTargets(TODAY_IN_SEOUL);
        then(reservationRepository).shouldHaveNoMoreInteractions();
    }

    private Reservation reservation(Long id, LocalDate checkOutDate) {
        Reservation reservation = new Reservation();
        reservation.setId(id);
        reservation.setCheck_out_date(checkOutDate);
        return reservation;
    }
}
