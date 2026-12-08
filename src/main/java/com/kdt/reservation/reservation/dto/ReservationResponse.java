package com.kdt.reservation.reservation.dto;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.payment.PayMethod;
import com.kdt.reservation.payment.PayStatus;
import com.kdt.reservation.payment.Payment;
import com.kdt.reservation.point.PointHistory;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReservationResponse(
        Long reservationId,
        ReservationStatus status,
        GuestSummary guest,
        AccommodationSummary accommodation,
        RoomSummary room,
        LocalDate checkInDate,
        LocalDate checkOutDate,
        int nights,
        int guestCount,
        int totalPrice,
        PaymentSummary payment,
        LocalDateTime createdAt,
        LocalDateTime cancelledAt
) {
    public static ReservationResponse from(Reservation reservation, int night,
                                           Payment payment, PointHistory pointHistory){
        Accommodation accommodation = reservation.getRoom().getAccommodation();

        //결제가 없으면(결제 전) payment는 null, 포인트 내역이 없으면(포인트 미사용) usedPoint는 0
        PaymentSummary paymentSummary = null;
        if(payment != null){
            int usedPoint = (pointHistory == null) ? 0 : pointHistory.getAmount();
            paymentSummary = new PaymentSummary(
                    payment.getId(),
                    payment.getPayMethod(),
                    payment.getPayStatus(),
                    payment.getAmount(),
                    usedPoint,
                    payment.getCreated_at(),
                    payment.getPaid_at(),
                    payment.getCancelled_at());
        }

        return new ReservationResponse(
                reservation.getId(),
                reservation.getStatus(),
                new GuestSummary(reservation.getUser().getId(), reservation.getUser().getName()),
                new AccommodationSummary(accommodation.getId(), accommodation.getName(), accommodation.getAddress()),
                new RoomSummary(reservation.getRoom().getId(), reservation.getRoom().getName()),
                reservation.getCheck_in_date(),
                reservation.getCheck_out_date(),
                night,
                reservation.getGuest_count(),
                reservation.getTotal_price(),
                paymentSummary,
                reservation.getCreated_at(),
                reservation.getCancelled_at()
        );
    }

    public record AccommodationSummary(
            Long accommodationId,
            String name,
            String address) {
    }

    public record PaymentSummary(
            Long paymentId,
            PayMethod method,
            PayStatus status,
            int amount,
            int usedPoint,
            LocalDateTime createdAt,
            LocalDateTime paidAt,
            LocalDateTime cancelledAt
    ) {
    }
}
