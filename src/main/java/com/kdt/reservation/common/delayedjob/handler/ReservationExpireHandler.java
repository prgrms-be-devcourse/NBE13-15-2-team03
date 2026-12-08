package com.kdt.reservation.common.delayedjob.handler;

import com.kdt.reservation.common.delayedjob.DelayedJobHandler;
import com.kdt.reservation.common.delayedjob.JobType;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.ReservationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpireHandler implements DelayedJobHandler {

    private final ReservationRepository reservationRepository;

    @Override
    public JobType type() {
        return JobType.RESERVATION_EXPIRE;
    }

    @Override
    @Transactional
    //PENDING 상태에서 FAILED로 바꾸는 과정
    public void handle(Long targetId) {
        //결제와 함께 일어나면 안되기 때문에 락을 통해 예약을 잠급니다
        Reservation reservation = this.reservationRepository.findWithLockById(targetId).orElse(null);
        if(reservation == null){
            log.error("can not find reservation");
            return;
        }

        if(reservation.getStatus() != ReservationStatus.PENDING){
            log.error("reservation Status mismatch");
            return;
        }

        reservation.setStatus(ReservationStatus.FAILED);
    }
}
