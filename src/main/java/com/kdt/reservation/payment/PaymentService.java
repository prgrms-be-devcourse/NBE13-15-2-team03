package com.kdt.reservation.payment;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.payment.dto.PaymentListResponse;
import com.kdt.reservation.payment.dto.PaymentRequest;
import com.kdt.reservation.payment.dto.PaymentResponse;
import com.kdt.reservation.point.*;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.ReservationStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final PointService pointService;
    private final PointHistoryRepository pointHistoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ApiResponse<PaymentResponse> executePay(Long reservationId,Long userId, PaymentRequest request){
        //해야할것 -> 결제가 되면 Reservatoin, Point, PointHistory 갱신
        //로직

        //1.예약 id로 예약을 가져온다
        //예약이 없는경우 404 RESERVATION_NOTFOUND
        Reservation reservation = this.reservationRepository.findWithLockById(reservationId)
                .orElseThrow(()-> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

        //사용자가 불일치할경우 403 RESERVATION_ACCESS_DENIED
        if(!reservation.getUser().getId().equals(userId))
            throw new BusinessException(ErrorCode.RESERVATION_ACCESS_DENIED);
        //상태가 PENDING이 아닌경우 409 RESERVATION_NOT_PAYABLE
        if(!reservation.getStatus().equals(ReservationStatus.PENDING))
            throw new BusinessException(ErrorCode.RESERVATION_NOT_PAYABLE);

        //2.request.usePoint를 보고 포인트를 얼마 사용할것인지 파악한다
        int usePoint = request.usePoint();
        int totalPrice = reservation.getTotal_price();
        //여기서 포인트가 0이 아닐때 락 걸림
        int amount = amountCalculate(totalPrice,usePoint,reservation);

        //청구서가 작성된 시각
        LocalDateTime createdAt = reservation.getCreated_at();
        //청구 이후 영수증 잉크가 찍힌 시각
        LocalDateTime paidAt = LocalDateTime.now();

        //10분이 지나 Reservation 무효화 및 Payment 무효화(기록을 위하여 저장)
        Long minutes = ChronoUnit.MINUTES.between(createdAt,paidAt);
        if(minutes>Reservation.PAYMENT_TIMEOUT.toMinutes()){
            reservation.setStatus(ReservationStatus.FAILED);
            Payment payment = new Payment(
                    reservation,
                    request.method(),
                    PayStatus.FAILED,
                    amount,
                    createdAt,
                    paidAt);
            this.paymentRepository.save(payment);
            throw new BusinessException(ErrorCode.RESERVATION_NOT_PAYABLE);
        }

        //3.payment 생성
        //결제를 PAID로 저장
        Payment payment = new Payment(
                reservation,
                request.method(),
                PayStatus.PAID,
                amount,
                createdAt,
                paidAt);
        this.paymentRepository.save(payment);
        //예약을 CONFIRMED로 저장
        reservation.setStatus(ReservationStatus.CONFIRMED);

        eventPublisher.publishEvent(new PaymentCompletedEvent(reservation.getId(), reservation.getCheck_out_date()));

        //4.포인트 생성 5%
        //reservation의 id를 통해 PointHistory를 조회하여 (할인 전 가격 - 포인트)
        //이후 잔여포인트에 생성된 포인트 합산하여 저장후 Point 객체 반환
        //소숫점 이하는 버립니다
        int earnedPoint = amount*5/100;

        PaymentResponse dto = PaymentResponse.from(payment,usePoint,earnedPoint);
        return ApiResponse.created(dto);
    }

    @Transactional(readOnly = true)
    public ApiResponse<PaymentListResponse> getPayment(Long reservationId,Long userId){
        //reservatonId로 결제건을 찾습니다
        Payment payment = this.paymentRepository.findByReservationId(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
        //결제에 사용된 User와 조회를 하려는 유저를 확인합니다
        if(!payment.getReservation().getUser().getId().equals(userId))
            throw new BusinessException(ErrorCode.RESERVATION_ACCESS_DENIED);

        int usedPoint = this.pointHistoryRepository.
                findByReservationIdAndPointType(reservationId, PointType.USE)
                .map(PointHistory::getAmount).orElse(0);

        //결제를 반환합니다
        PaymentListResponse dto = PaymentListResponse.from(payment,usedPoint);
        return ApiResponse.success(dto);
    }

    private int amountCalculate(int totalPrice,int usePoint,Reservation reservation){
        //usePoint가 0인경우 포인트 없이 결제를 진행한다
        if(usePoint ==0)
            return totalPrice;
        //PointService.use를 사용하여 pointHistory를 갱신하고 Point 테이블에서 사용된 포인트만큼 차감시킨다
        pointService.use(reservation, usePoint);
        return totalPrice-usePoint;
    }

}
