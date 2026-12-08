package com.kdt.reservation.common.delayedjob.handler;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.ReservationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;

// ReservationExpireHandler 테스트 (결제 기한이 지난 예약 만료)
@ExtendWith(MockitoExtension.class)
class ReservationExpireHandlerTest {

    @Mock
    private ReservationRepository reservationRepository;

    @InjectMocks
    private ReservationExpireHandler handler;

    @Test
    @DisplayName("PENDING 예약은 FAILED로 바꾼다")
    void handle_pending() {
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation));

        handler.handle(501L);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.FAILED);
    }

    @ParameterizedTest
    @EnumSource(value = ReservationStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("PENDING이 아닌 예약은 상태를 바꾸지 않는다")
    void handle_notPending(ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setStatus(status);
        given(reservationRepository.findWithLockById(501L)).willReturn(Optional.of(reservation));

        handler.handle(501L);

        assertThat(reservation.getStatus()).isEqualTo(status);
    }

    @Test
    @DisplayName("예약이 없으면 예외 없이 끝낸다")
    void handle_notFound() {
        given(reservationRepository.findWithLockById(999L)).willReturn(Optional.empty());

        assertThatCode(() -> handler.handle(999L)).doesNotThrowAnyException();
    }
}
