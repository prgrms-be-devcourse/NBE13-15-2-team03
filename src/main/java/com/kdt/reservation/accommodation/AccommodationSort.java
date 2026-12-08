package com.kdt.reservation.accommodation;

// 숙소 목록 정렬 기준 (명세 6.1)
public enum AccommodationSort {
    LATEST,      // 최근 등록순 (기본값)
    PRICE_ASC,   // 최저가가 낮은 순
    PRICE_DESC   // 최저가가 높은 순
}
