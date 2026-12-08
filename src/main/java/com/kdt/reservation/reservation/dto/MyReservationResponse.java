package com.kdt.reservation.reservation.dto;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 사용 API: GET /api/reservations/me (변경 전 이름: MyReservationListResponse)
public record MyReservationResponse(
        Long reservationId,
        ReservationStatus status,
        //accommodation.accommodationId
        //accommodation.name
        AccommodationSummary accommodation,
        //room.roomId
        //room.name
        RoomSummary room,
        LocalDate checkInDate,
        LocalDate checkOutDate,
        int guestCount,
        int totalPrice,
        boolean hasReview,
        LocalDateTime createdAt
) {
    public record AccommodationSummary(Long accommodationId, String name){}
    public static MyReservationResponse from(Reservation reservation, boolean hasReview){
        return new MyReservationResponse(
                reservation.getId(),
                reservation.getStatus(),
                new AccommodationSummary(reservation.getRoom().getAccommodation().getId(),
                        reservation.getRoom().getAccommodation().getName()),
                new RoomSummary(reservation.getRoom().getId(),
                        reservation.getRoom().getName()),
                reservation.getCheck_in_date(),
                reservation.getCheck_out_date(),
                reservation.getGuest_count(),
                reservation.getTotal_price(),
                hasReview,
                reservation.getCreated_at()
        );
    }
}
