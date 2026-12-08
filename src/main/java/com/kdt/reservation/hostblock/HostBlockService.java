package com.kdt.reservation.hostblock;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.hostblock.dto.HostBlockRequest;
import com.kdt.reservation.hostblock.dto.HostBlockResponse;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.user.Role;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.UserService;
import com.kdt.reservation.user.Users;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * 호스트의 게스트 차단 (블랙리스트)
 * 차단된 게스트는 그 호스트의 숙소만 새로 예약할 수 없다. 로그인·조회·다른 숙소 예약은 그대로
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HostBlockService {

    private final HostBlockRepository hostBlockRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final ReservationRepository reservationRepository;

    /** 차단 */
    @Transactional
    public HostBlockResponse block(Long hostId, HostBlockRequest request) {
        Users host = userService.findActiveUser(hostId);
        Long guestId = request.guestId();

        // 1. 자기 자신은 차단 불가
        if (hostId.equals(guestId)) {
            throw new BusinessException(ErrorCode.BLOCK_NOT_ALLOWED);
        }

        // 2. 탈퇴하지 않은 GUEST 만 차단 가능
        //    없는 회원도 같은 400 으로 돌려준다 (회원 번호가 존재하는지 알려 주지 않게)
        Users guest = userRepository.findById(guestId)
                .filter(u -> !u.isDeleted())
                .filter(u -> u.getRole() == Role.GUEST)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_ALLOWED));

        // 3. 내 숙소에 예약한 적 있는 손님만 차단 가능
        if (!reservationRepository.existsByHostIdAndGuestId(hostId, guestId)) {
            throw new BusinessException(ErrorCode.BLOCK_NOT_ALLOWED);
        }

        // 4. 이미 차단함
        if (hostBlockRepository.existsByHostIdAndGuestId(hostId, guestId)) {
            throw new BusinessException(ErrorCode.GUEST_ALREADY_BLOCKED);
        }

        // 5. 저장. 동시에 두 번 눌러서 4번을 둘 다 통과해도, DB 의 UNIQUE 제약이 하나를 막는다
        try {
            HostBlock saved = hostBlockRepository.saveAndFlush(HostBlock.create(host, guest, request.reason()));
            return HostBlockResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.GUEST_ALREADY_BLOCKED);
        }
    }

    /** 해제 */
    @Transactional
    public void unblock(Long hostId, Long guestId) {
        userService.findActiveUser(hostId);
        HostBlock block = hostBlockRepository.findByHostIdAndGuestId(hostId, guestId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND));
        hostBlockRepository.delete(block);
    }

    /** 내 차단 목록 */
    public Page<HostBlockResponse> getMyBlocks(Long hostId, Pageable pageable) {
        userService.findActiveUser(hostId);
        return hostBlockRepository.findAllByHostId(hostId, pageable).map(HostBlockResponse::from);
    }

    /**
     * 예약 생성에서 쓰는 확인 (ReservationService 에서 호출)
     * @return 이 호스트가 이 게스트를 차단했으면 true
     */
    public boolean isBlocked(Long hostId, Long guestId) {
        return hostBlockRepository.existsByHostIdAndGuestId(hostId, guestId);
    }

    // hostIds 중 이 게스트를 차단한 호스트 id 모음. 목록 화면에서 방마다 isBlocked 를 부르지 않으려고 (N+1 방지)
    public Set<Long> findBlockingHostIds(Long guestId, Collection<Long> hostIds) {
        // in () 에 빈 목록을 넣으면 SQL 에러라서 먼저 거른다
        if (hostIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(hostBlockRepository.findBlockingHostIds(guestId, hostIds));
    }
}