package com.kdt.reservation.common.delayedjob.handler;

import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.point.PointHistoryRepository;
import com.kdt.reservation.point.PointRepository;
import com.kdt.reservation.point.PointService;
import com.kdt.reservation.point.PointType;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

// PointEarnHandler 테스트 (체크아웃 후 포인트 적립)
@ExtendWith(MockitoExtension.class)
class PointEarnHandlerTest {

    private static final LocalDate CHECKOUT_DATE = LocalDate.of(2026, 12, 26);
    private static final Long USER_ID = 7L;

    @Mock
    private PointHistoryRepository pointHistoryRepository;

    @Mock
    private PointRepository pointRepository;

    @Mock
    private PointService pointService;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private PointEarnPolicy pointEarnPolicy;

    @InjectMocks
    private PointEarnHandler handler;

    @Test
    @DisplayName("CONFIRMED이고 적립 내역이 없으며 적립 시각이 지났으면 적립한다")
    void handle_earns() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        given(reservation.getUser().getId()).willReturn(USER_ID);
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation));
        given(pointHistoryRepository.existsByReservationIdAndPointType(501L, PointType.EARN)).willReturn(false);
        given(pointEarnPolicy.isEarnable(CHECKOUT_DATE)).willReturn(true);
        given(pointRepository.existsByUserId(USER_ID)).willReturn(true);

        handler.handle(501L);

        then(pointService).should().earn(reservation);
    }

    @Test
    @DisplayName("이미 적립 내역이 있으면 적립하지 않는다")
    void handle_alreadyEarned() {
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation(ReservationStatus.CONFIRMED)));
        given(pointHistoryRepository.existsByReservationIdAndPointType(501L, PointType.EARN)).willReturn(true);

        handler.handle(501L);

        then(pointService).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @EnumSource(value = ReservationStatus.class, names = "CONFIRMED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("CONFIRMED가 아닌 예약은 적립하지 않는다")
    void handle_notConfirmed(ReservationStatus status) {
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation(status)));

        handler.handle(501L);

        then(pointService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("적립 시각 전이면 적립하지 않는다")
    void handle_beforeEarnTime() {
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation(ReservationStatus.CONFIRMED)));
        given(pointEarnPolicy.isEarnable(CHECKOUT_DATE)).willReturn(false);

        handler.handle(501L);

        then(pointService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("포인트 계좌가 없으면 예외 없이 끝내고 적립하지 않는다")
    void handle_pointNotFound() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        given(reservation.getUser().getId()).willReturn(USER_ID);
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation));
        given(pointHistoryRepository.existsByReservationIdAndPointType(501L, PointType.EARN)).willReturn(false);
        given(pointEarnPolicy.isEarnable(CHECKOUT_DATE)).willReturn(true);
        given(pointRepository.existsByUserId(USER_ID)).willReturn(false);

        assertThatCode(() -> handler.handle(501L)).doesNotThrowAnyException();

        then(pointService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("예약이 없으면 예외 없이 끝내고 적립하지 않는다")
    void handle_notFound() {
        given(reservationRepository.findWithLockById(999L)).willReturn(Optional.empty());

        assertThatCode(() -> handler.handle(999L)).doesNotThrowAnyException();

        then(pointService).shouldHaveNoInteractions();
    }

    private Reservation reservation(ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setId(501L);
        reservation.setUser(mock(Users.class));
        reservation.setStatus(status);
        reservation.setCheck_out_date(CHECKOUT_DATE);
        return reservation;
    }
}
