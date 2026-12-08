package com.kdt.reservation.payment.dto;

import com.kdt.reservation.payment.PayMethod;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PaymentRequest(
        @NotNull PayMethod method,
        @Min(0) int usePoint
) {
}
