package com.kdt.reservation.hostblock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.hostblock.dto.HostBlockRequest;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.user.Role;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.UserService;
import com.kdt.reservation.user.Users;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * 호스트 차단 규칙 테스트 (DB 없이 Mock)
 */
@ExtendWith(MockitoExtension.class)
class HostBlockServiceTest {

    private static final Long HOST_ID = 7L;
    private static final Long GUEST_ID = 36L;

    @Mock private HostBlockRepository hostBlockRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private ReservationRepository reservationRepository;

    @InjectMocks
    private HostBlockService hostBlockService;

    private Users user(Long id, Role role) {
        Users user = mock(Users.class);
        given(user.getId()).willReturn(id);
        given(user.getRole()).willReturn(role);
        given(user.isDeleted()).willReturn(false);
        return user;
    }

    private HostBlockRequest request() {
        return new HostBlockRequest(GUEST_ID, "노쇼");
    }

    @Test
    @DisplayName("내 숙소에 예약한 GUEST 를 차단하면 저장한다")
    void block_success() {
        Users host = mock(Users.class);
        Users guest = user(GUEST_ID, Role.GUEST);
        given(userService.findActiveUser(HOST_ID)).willReturn(host);
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.of(guest));
        given(reservationRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(true);
        given(hostBlockRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(false);
        given(hostBlockRepository.saveAndFlush(any(HostBlock.class))).willAnswer(inv -> inv.getArgument(0));

        var response = hostBlockService.block(HOST_ID, request());

        assertThat(response.guestId()).isEqualTo(GUEST_ID);
        assertThat(response.reason()).isEqualTo("노쇼");
    }

    @Test
    @DisplayName("자기 자신은 차단할 수 없다")
    void block_self() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, new HostBlockRequest(HOST_ID, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BLOCK_NOT_ALLOWED);
    }

    @Test
    @DisplayName("GUEST 가 아니면 차단할 수 없다")
    void block_notGuest() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        Users otherHost = mock(Users.class);
        given(otherHost.isDeleted()).willReturn(false);
        given(otherHost.getRole()).willReturn(Role.HOST);
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.of(otherHost));

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, request()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BLOCK_NOT_ALLOWED);
    }

    @Test
    @DisplayName("없는 회원도 같은 400 으로 거절한다")
    void block_unknownUser() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, request()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BLOCK_NOT_ALLOWED);
    }

    @Test
    @DisplayName("내 숙소에 예약한 적 없는 게스트는 차단할 수 없다")
    void block_noReservation() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        Users guest = mock(Users.class);
        given(guest.isDeleted()).willReturn(false);
        given(guest.getRole()).willReturn(Role.GUEST);
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.of(guest));
        given(reservationRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(false);

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, request()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BLOCK_NOT_ALLOWED);
        verify(hostBlockRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("이미 차단한 게스트면 409")
    void block_already() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        Users guest = mock(Users.class);
        given(guest.isDeleted()).willReturn(false);
        given(guest.getRole()).willReturn(Role.GUEST);
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.of(guest));
        given(reservationRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(true);
        given(hostBlockRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(true);

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, request()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.GUEST_ALREADY_BLOCKED);
    }

    @Test
    @DisplayName("동시에 저장돼서 UNIQUE 제약에 걸려도 409")
    void block_uniqueViolation() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        Users guest = mock(Users.class);
        given(guest.isDeleted()).willReturn(false);
        given(guest.getRole()).willReturn(Role.GUEST);
        given(userRepository.findById(GUEST_ID)).willReturn(Optional.of(guest));
        given(reservationRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(true);
        given(hostBlockRepository.existsByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(false);
        given(hostBlockRepository.saveAndFlush(any(HostBlock.class)))
                .willThrow(new DataIntegrityViolationException("uk_host_block"));

        assertThatThrownBy(() -> hostBlockService.block(HOST_ID, request()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.GUEST_ALREADY_BLOCKED);
    }

    @Test
    @DisplayName("차단 내역이 없는데 해제하면 404")
    void unblock_notFound() {
        given(hostBlockRepository.findByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> hostBlockService.unblock(HOST_ID, GUEST_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BLOCK_NOT_FOUND);
    }

    @Test
    @DisplayName("해제하면 그 차단 줄을 지운다")
    void unblock_success() {
        HostBlock block = mock(HostBlock.class);
        given(hostBlockRepository.findByHostIdAndGuestId(HOST_ID, GUEST_ID)).willReturn(Optional.of(block));

        hostBlockService.unblock(HOST_ID, GUEST_ID);

        verify(hostBlockRepository).delete(block);
    }
}