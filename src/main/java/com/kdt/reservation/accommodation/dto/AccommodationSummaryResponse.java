package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationType;

// 숙소 목록 조회 응답의 항목 하나 (명세 6.1)
public record AccommodationSummaryResponse(
        Long accommodationId,
        String name,
        AccommodationType type,
        String region,
        String address,         // 상세 주소는 넣지 않는다
        String thumbnailUrl,    // 대표 이미지(id 가 가장 작은 이미지). 이미지가 없으면 null
        Integer minPrice,       // 판매 중인 객실의 최저 1박 가격. 판매 중인 객실이 없으면 null
        double averageRating,
        long reviewCount
) {

    public static AccommodationSummaryResponse of(Accommodation accommodation, String thumbnailUrl,
                                                  Integer minPrice, double averageRating, long reviewCount) {
        return new AccommodationSummaryResponse(
                accommodation.getId(),
                accommodation.getName(),
                accommodation.getType(),
                accommodation.getRegion(),
                accommodation.getAddress(),
                thumbnailUrl,
                minPrice,
                averageRating,
                reviewCount
        );
    }
}
