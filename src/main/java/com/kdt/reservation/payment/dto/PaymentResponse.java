package com.kdt.reservation.payment.dto;

import com.kdt.reservation.payment.PayMethod;
import com.kdt.reservation.payment.PayStatus;
import com.kdt.reservation.payment.Payment;
import com.kdt.reservation.reservation.ReservationStatus;

import java.time.LocalDateTime;

public record PaymentResponse(
        Long paymentId,
        Long reservationId,
        ReservationStatus reservationStatus,
        PayMethod method,
        PayStatus status,
        int amount,
        int usedPoint,
        int earnedPoint,
        LocalDateTime paidAt
) {
    public static PaymentResponse from(Payment payment,int usePoint,int earnedPoint){
        return new PaymentResponse(
                payment.getId(),
                payment.getReservation().getId(),
                payment.getReservation().getStatus(),
                payment.getPayMethod(),
                payment.getPayStatus(),
                payment.getAmount(),
                usePoint,
                earnedPoint,
                payment.getPaid_at()
        );
    }
}
