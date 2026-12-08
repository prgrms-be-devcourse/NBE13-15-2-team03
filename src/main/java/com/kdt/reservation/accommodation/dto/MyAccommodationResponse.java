package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationType;

import java.time.LocalDateTime;

// 내 숙소 목록 응답의 항목 하나 (명세 7.1)
public record MyAccommodationResponse(
        Long accommodationId,
        String name,
        AccommodationType type,
        String region,
        String address,
        String thumbnailUrl,    // 대표 이미지(id 가 가장 작은 이미지). 이미지가 없으면 null
        long roomCount,         // 삭제되지 않은 객실 수
        LocalDateTime createdAt
) {

    public static MyAccommodationResponse of(Accommodation accommodation, String thumbnailUrl, long roomCount) {
        return new MyAccommodationResponse(
                accommodation.getId(),
                accommodation.getName(),
                accommodation.getType(),
                accommodation.getRegion(),
                accommodation.getAddress(),
                thumbnailUrl,
                roomCount,
                accommodation.getCreated_at()
        );
    }
}
