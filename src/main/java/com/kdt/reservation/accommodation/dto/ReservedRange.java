package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.reservation.Reservation;

import java.time.LocalDate;

// 사용 API: GET /api/accommodations/{id}/reserved-dates (변경 전 이름: reservedRanges)
public record ReservedRange(
        LocalDate checkInDate,
        LocalDate checkOutDate
) {
    public static ReservedRange from(Reservation r){
        return new ReservedRange(r.getCheck_in_date(),r.getCheck_out_date());
    }

}
