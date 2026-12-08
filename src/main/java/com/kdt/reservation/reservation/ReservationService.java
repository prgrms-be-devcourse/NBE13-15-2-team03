package com.kdt.reservation.reservation;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.hostblock.HostBlockService;
import com.kdt.reservation.payment.PayStatus;
import com.kdt.reservation.payment.Payment;
import com.kdt.reservation.payment.PaymentRepository;
import com.kdt.reservation.point.*;
import com.kdt.reservation.reservation.dto.AccommodationReservationResponse;
import com.kdt.reservation.reservation.dto.CancelReservationResponse;
import com.kdt.reservation.reservation.dto.CreateReservationRequest;
import com.kdt.reservation.reservation.dto.CreateReservationResponse;
import com.kdt.reservation.reservation.dto.MyReservationResponse;
import com.kdt.reservation.reservation.dto.ReservationResponse;
import com.kdt.reservation.review.ReviewRepository;
import com.kdt.reservation.room.Room;
import com.kdt.reservation.room.RoomRepository;
import com.kdt.reservation.user.Role;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.Users;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReservationService {
    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;
    private final PointService pointService;
    private final AccommodationRepository accommodationRepository;
    private final HostBlockService hostBlockService; // 임재상 추가 - 호스트 차단 서비스
    private final ApplicationEventPublisher applicationEventPublisher;


    //9.1 예약 생성
    @Transactional
    public ApiResponse<CreateReservationResponse> create(CreateReservationRequest request, Long userId) {
        //체크아웃은 체크인보다 뒤여야 함 (nights가 0 이하가 되면 금액이 0/음수가 됨)
        if (!request.checkOutDate().isAfter(request.checkInDate()))
            throw new BusinessException(ErrorCode.INVALID_DATE_RANGE);

        //방 찾기
        //방이 없는경우 ROOM_NOT_FOUND 예외처리 (예외 아직 미구현상태, 이름 수정 필요)
        //roomId로 접근에 락을 겁니다
        Room room = this.roomRepository.findWithLockById(request.roomId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));
        //삭제된 방인경우 deleted_at 값이 존재하므로 null이 아니면 ROOM_NOT_AVAILABLE
        if (room.getDeleted_at() != null)
            throw new BusinessException(ErrorCode.ROOM_NOT_AVAILABLE);

        // 임재상 추가 - 숙소 주인이 이 게스트를 차단했으면 예약 불가 (메시지는 차단 사실을 드러내지 않게)
        if (hostBlockService.isBlocked(room.getAccommodation().getUser().getId(), userId)) {
            throw new BusinessException(ErrorCode.BLOCKED_BY_HOST);
        }

        //예약인원이 최대 수용인원보다 많을경우
        if (request.guestCount() > room.getMax_capacity())
            throw new BusinessException(ErrorCode.GUEST_COUNT_EXCEEDED);

        //같은 방에 겹치는 예약이 있으면 거절 (Room 락을 잡은 뒤라 동시 요청도 한 줄로 검사됨)
        //PENDING은 결제 대기 중이라 방을 잡고 있는 것으로 보고, CANCELLED/FAILED는 방을 비운 것으로 본다
        if (this.reservationRepository.existsOverlapping(
                room.getId(),
                request.checkInDate(),
                request.checkOutDate(),
                List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED))) {
            throw new BusinessException(ErrorCode.RESERVATION_DATE_CONFLICT);
        }

        //LocalDateTime은 년/월/일/시간/분/초 가 각각 객체라서 int로 뽑으면 안된다고 합니다
        //그렇기에 ChoroUnit.DAYS.between()을 사용하였습니다
        int nights = (int) ChronoUnit.DAYS.between(request.checkInDate(), request.checkOutDate());

        //초과인원은 입력받은인원-statndard수용인원으로 계산하였습니다
        int extraPerson = request.guestCount() - room.getStandard_capacity();
        //추가인원이 없는경우 0으로 처리하여 추가요금계산을 처리했습니다.
        if (extraPerson < 0)
            extraPerson = 0;
        LocalDateTime createtime = LocalDateTime.now();
        LocalDateTime deadline = createtime.plus(Reservation.PAYMENT_TIMEOUT);

        int totalprice = room.getPrice() * nights
                + room.getExtra_person_fee() * extraPerson * nights;
        //반환시켜줘야할 DTO 내용
        //reservationId, status, totalPrice,nights,paymentDeadline

        //User
        Users user = this.userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        Reservation reservation = new Reservation(user, room, request.guestCount(), totalprice, ReservationStatus.PENDING,
                request.checkInDate(), request.checkOutDate(), createtime);

        Reservation saved = this.reservationRepository.save(reservation);
        this.applicationEventPublisher.publishEvent(new ReservationCreatedEvent(saved.getId()));
        CreateReservationResponse dto = CreateReservationResponse.from(saved, nights, deadline);
        return ApiResponse.created(dto);

    }

    //9.2 내 예약 목록
    @Transactional(readOnly = true)
    public ApiResponse<PageResponse<MyReservationResponse>> findMyReservations(Long userId, ReservationStatus status, Pageable pageable) {
        //내 예약이 존재 하는지 먼저 확인, 없으면 일단 401 UNAUTHORIZED
        this.userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        //로직

        //1.페이지size만큼 reservation 가져오기
        Page<Reservation> allByUserId = this.reservationRepository.findAllByUserId(userId, status, pageable);
        //2.SET을 만들어서 사용되는 Reservaion_id 저장하기)
        List<Reservation> reservationList = allByUserId.getContent();
        Set<Long> idSet = new HashSet<>();
        //리뷰 조회를 위한 set
        for (Reservation reservation : reservationList) {
            idSet.add(reservation.getId());
        }
        //리뷰가 있는 id들을 모아놓은 List
        Set<Long> hasReviewList = this.reviewRepository.findByReservationId(idSet);

        Page<MyReservationResponse> dto = allByUserId.map(reservation ->
                MyReservationResponse.from(reservation, hasReviewList.contains(reservation.getId())));
        return ApiResponse.page(dto);


    }

    //9.3 예약 상세
    @Transactional(readOnly = true)
    public ApiResponse<ReservationResponse> findReservationDetail(Long reservationId, Long userId){
        Reservation reservation = this.reservationRepository.findById(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
        //예약자 본인이거나 숙소를 등록한 host이면 볼 수 있다
        if(!reservation.getUser().getId().equals(userId)
        &&!reservation.getRoom().getAccommodation().getUser().getId().equals(userId))
            throw new BusinessException(ErrorCode.RESERVATION_ACCESS_DENIED);
        //결제내역을 확인하는데 만약없으면 null(pending)
        Payment payment = this.paymentRepository.findByReservationId(reservationId).orElse(null);
        PointHistory pointHistory  = this.pointHistoryRepository.findByReservationIdAndPointType(reservationId,PointType.USE).orElse(null);
        int night = (int)ChronoUnit.DAYS.between(reservation.getCheck_in_date(),reservation.getCheck_out_date());

        ReservationResponse dto = ReservationResponse.from(reservation,night,payment,pointHistory);
        return ApiResponse.success(dto);
    }


    //9.4 예약 취소
    @Transactional
    public ApiResponse<CancelReservationResponse> cancel(Long reservationId, Long userId) {
        //1.예약을 검색
        //GUEST가 예약을 하는 과정에서 HOST가 취소하는 문제 방지
        Reservation reservation = this.reservationRepository.findWithLockById(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
        //2.해당 예약에서 유저id와 현재 userId 비교 (UNAUTHORIZED 대신 RESERVATION_ACCESS_DENEID)
        if (!reservation.getUser().getId().equals(userId))
            throw new BusinessException(ErrorCode.RESERVATION_ACCESS_DENIED);
        //3. 상태카 pending 혹은 confirm일때만 예약 취소가능
        if (reservation.getStatus() != ReservationStatus.PENDING && reservation.getStatus() != ReservationStatus.CONFIRMED)
            throw new BusinessException(ErrorCode.RESERVATION_ALREADY_CANCELLED);
        //4.체크인 전날까지만 취소 가능
        LocalDate today = LocalDate.now(this.clock);
        if (!today.isBefore(reservation.getCheck_in_date()))
            throw new BusinessException(ErrorCode.CANCEL_PERIOD_EXPIRED);

        Integer refundPoint = 0;
        Integer amount = null;
        LocalDateTime cancelTime = LocalDateTime.now(this.clock);
        //예약을 취소 가능한 경우 아래 코드 실행
        //5.confirm 이었으면 conceled로 바꾸고, 사용한 포인트를 돌려주고 refund 내역을 남긴다
        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            //*1 예약이 CONFIRMED 되었으면 결제 내역의 PAID 또한 CANCELLED로 수정
            // 계산 내역을 찾지 못하면,, 404 상태코드를 보기 위해 일단은 RESERVATION_NOT_FOUND로 두었습니다
            Payment payment = this.paymentRepository.findByReservationId(reservationId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
            payment.setPayStatus(PayStatus.CANCELLED);
            payment.setCancelled_at(cancelTime);
            amount = payment.getAmount();

            //refund 메서드를 통해서 히스토리에 REFUND ENUM으로 기록하고
            //getBalance+(사용한 포인트) 작업까지 한다.
            this.pointService.refund(reservation);
            //히스토리에 저장한 amount(포인트 사용/적립/리펀드 액수를 가져오기 위해
            PointHistory pointHistory = this.pointHistoryRepository.
                    findByReservationIdAndPointType(reservationId, PointType.REFUND).orElse(null);

            //반환된 포인트가 없으면, 상태가
            //결제는 되었는데 포인트를 사용 안한것, 그래서 refund가 동작을 안한것이고
            //PointHistory에 기록이 안되는 것이다. 에러가 아님, 없는경우는 위에서 정한 refundPoint=0을 수정하지 않는다

            if (pointHistory != null)
                refundPoint = pointHistory.getAmount();
        }
        //6.예약을 cancelled로 바꾸고 cancelledAt을 기록한다
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelled_at(cancelTime);

        CancelReservationResponse dto = CancelReservationResponse.from(reservation, cancelTime, amount, refundPoint);
        return ApiResponse.success(dto);
    }

    //9.5 숙소의 예약 목록 조회
    @Transactional(readOnly = true)
    public ApiResponse<PageResponse<AccommodationReservationResponse>> getList(Long accommodationId,
                                                     ReservationStatus status,
                                                     Long roomId,
                                                     Pageable pageable,
                                                     Long userId) {
        //USER가 없는경우 404 ErrorCode.USER_NOT_FOUND ->이거는 리팩토링에서 날리고 재상님이 만드신 메서드 사용
        Users user = this.userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        //Host가 아닌경우 403 ErrorCode.FORBIDDEN
        if (!user.getRole().equals(Role.HOST))
            throw new BusinessException(ErrorCode.FORBIDDEN);
        //조회시도하는 유저가 accommodation을 소유하고 있는 유저인지 확인후 아닌경우 403 ErrorCode.NOT_ACCOMMODATION_OWNER
        Accommodation accommodation = this.accommodationRepository.findById(accommodationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND));
        if (!accommodation.getUser().getId().equals(userId))
            throw new BusinessException(ErrorCode.NOT_ACCOMMODATION_OWNER);

        //숙소Id와 roomId 조회를 통해 해당 숙소의 예약들을 가져온다
        Page<Reservation> reservationList = this.reservationRepository.
                findReservationList(accommodationId, roomId, status, PageRequest.of(pageable.getPageNumber(),pageable.getPageSize()));

        Page<AccommodationReservationResponse> dto = reservationList.map(reservation -> AccommodationReservationResponse.from(reservation));
        return ApiResponse.page(dto);



    }


    @Transactional(readOnly = true)
    public Reservation getOrThrow(Long id) {
        return this.reservationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
    }
}
