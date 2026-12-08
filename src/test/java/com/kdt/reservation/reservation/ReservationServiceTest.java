package com.kdt.reservation.reservation;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.hostblock.HostBlockService;
import com.kdt.reservation.reservation.dto.CreateReservationRequest;
import com.kdt.reservation.review.ReviewRepository;
import com.kdt.reservation.room.Room;
import com.kdt.reservation.room.RoomRepository;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

// ReservationService 테스트 (예약 단건 조회, 예약 생성 시 이벤트 발행)
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private HostBlockService hostBlockService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private ReservationService reservationService;

    @Test
    @DisplayName("예약을 생성하면 저장된 예약 ID로 예약 생성 이벤트를 발행한다")
    void create_publishesCreatedEvent() {
        Users host = mock(Users.class);
        given(host.getId()).willReturn(2L);
        Accommodation accommodation = new Accommodation();
        accommodation.setUser(host);
        Room room = new Room();
        room.setAccommodation(accommodation);
        room.setStandard_capacity(2);
        room.setMax_capacity(4);
        room.setPrice(100_000);
        Reservation saved = new Reservation();
        saved.setId(501L);
        given(roomRepository.findWithLockById(10L)).willReturn(Optional.of(room));
        given(userRepository.findById(1L)).willReturn(Optional.of(mock(Users.class)));
        given(reservationRepository.save(any(Reservation.class))).willReturn(saved);
        CreateReservationRequest request = new CreateReservationRequest(
                10L, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 26), 2);

        reservationService.create(request, 1L);

        then(applicationEventPublisher).should().publishEvent(new ReservationCreatedEvent(501L));
    }

    @Test
    @DisplayName("예약이 있으면 예약 엔티티를 돌려준다")
    void getOrThrow_found() {
        Reservation reservation = new Reservation();
        given(reservationRepository.findById(501L)).willReturn(Optional.of(reservation));

        assertThat(reservationService.getOrThrow(501L)).isSameAs(reservation);
    }

    @Test
    @DisplayName("예약이 없으면 RESERVATION_NOT_FOUND를 던진다")
    void getOrThrow_notFound() {
        given(reservationRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> reservationService.getOrThrow(999L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);
    }
}
