package com.kdt.reservation.common.delayedjob.handler;

import com.kdt.reservation.common.delayedjob.DelayedJobHandler;
import com.kdt.reservation.common.delayedjob.JobType;
import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.point.PointHistoryRepository;
import com.kdt.reservation.point.PointRepository;
import com.kdt.reservation.point.PointService;
import com.kdt.reservation.point.PointType;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.ReservationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class PointEarnHandler implements DelayedJobHandler {
    private final PointHistoryRepository pointHistoryRepository;
    private final PointRepository pointRepository;
    private final PointService pointService;
    private final ReservationRepository reservationRepository;
    private final PointEarnPolicy pointEarnPolicy;

    @Override
    public JobType type() {
        return JobType.POINT_EARN;
    }

    @Override
    @Transactional
    public void handle(Long targetId) {
        //포인트 적립 시접은 체크아웃 다음날 11시
        //targetId는 reservatoinId

        Reservation reservation = reservationRepository.findWithLockById(targetId).orElse(null);
        if(reservation == null){
            log.error("can not find reservation");
            return;
        }

        Long userId = reservation.getUser().getId();
        LocalDate checkOutDate = reservation.getCheck_out_date();
        ReservationStatus status = reservation.getStatus();

        boolean alreadyEarn = this.pointHistoryRepository
                .existsByReservationIdAndPointType(reservation.getId(), PointType.EARN);
        if(alreadyEarn){
            log.error("point history already exists");
            return;
        }

        //다시한번 Status가 confirmed인지 확인
        if(status != ReservationStatus.CONFIRMED){
            log.warn("reservation Status mismatch");
            return;
        }

        //적립 시각이 지났는지 확인
        if (!this.pointEarnPolicy.isEarnable(checkOutDate)) {
            return;
        }

        if (!this.pointRepository.existsByUserId(userId)) {
            log.error("can not find point. reservationId={}, userId={}", targetId, userId);
            return;
        }

        pointService.earn(reservation);


    }
}
