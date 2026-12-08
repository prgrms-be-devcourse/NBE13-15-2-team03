package com.kdt.reservation.payment.dto;

import com.kdt.reservation.payment.PayMethod;
import com.kdt.reservation.payment.PayStatus;
import com.kdt.reservation.payment.Payment;

import java.time.LocalDateTime;

public record PaymentListResponse(
        Long paymentId,
        PayMethod method,
        PayStatus status,
        int amount,
        int usedPoint,
        LocalDateTime createdAt,
        LocalDateTime paidAt,
        LocalDateTime cancelledAt
) {
    public static PaymentListResponse from(Payment payment,int usedPoint) {
        return new PaymentListResponse(
                payment.getId(),
                payment.getPayMethod(),
                payment.getPayStatus(),
                payment.getAmount(),
                usedPoint,
                payment.getCreated_at(),
                payment.getPaid_at(),
                payment.getCancelled_at()
                );
    }
}
