package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.AccommodationSort;
import com.kdt.reservation.accommodation.AccommodationType;

import java.time.LocalDate;
import java.util.List;

// 숙소 목록 조회의 검색 조건 (명세 6.1). 보내지 않은 조건은 null 이다.
public record AccommodationSearchCondition(
        String region,
        AccommodationType type,
        List<Long> featureIds,
        Integer minPrice,
        Integer maxPrice,
        Integer guestCount,
        LocalDate checkIn,
        LocalDate checkOut,
        AccommodationSort sort
) {

    // 날짜 조건을 보냈는지. 한쪽만 보낸 요청은 서비스에서 400 으로 거른다.
    public boolean hasDateCondition() {
        return checkIn != null && checkOut != null;
    }

    // 객실 기준 조건(가격·인원·날짜)을 하나라도 보냈는지
    public boolean hasRoomCondition() {
        return minPrice != null || maxPrice != null || guestCount != null || hasDateCondition();
    }
}
