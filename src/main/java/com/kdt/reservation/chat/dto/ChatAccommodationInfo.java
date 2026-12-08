package com.kdt.reservation.chat.dto;

import com.kdt.reservation.accommodation.Accommodation;

public record ChatAccommodationInfo(
        Long id,
        String name
) {
    public static ChatAccommodationInfo of(Accommodation accommodation) {
        return new ChatAccommodationInfo(accommodation.getId(), accommodation.getName());
    }
}