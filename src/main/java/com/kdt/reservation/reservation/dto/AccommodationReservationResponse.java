package com.kdt.reservation.reservation.dto;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 사용 API: GET /api/accommodations/{id}/reservations (변경 전 이름: ReservedListResponse)
//숙소의 예약목록 응답 DTO
public record AccommodationReservationResponse(
        Long reservationId,
        ReservationStatus status,
        RoomSummary room,
        GuestSummary guest,
        LocalDate checkInDate,
        LocalDate checkOutDate,
        int guestCount,
        int totalPrice,
        LocalDateTime createdAt
) {
    public static AccommodationReservationResponse from(Reservation reservation){
        return new AccommodationReservationResponse(
                reservation.getId(),
                reservation.getStatus(),
                new RoomSummary(reservation.getRoom().getId(),
                        reservation.getRoom().getName()),
                new GuestSummary(reservation.getUser().getId(),
                        reservation.getUser().getName()),
                reservation.getCheck_in_date(),
                reservation.getCheck_out_date(),
                reservation.getGuest_count(),
                reservation.getTotal_price(),
                reservation.getCreated_at()
        );
    }
}
