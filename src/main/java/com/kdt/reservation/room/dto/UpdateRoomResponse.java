package com.kdt.reservation.room.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;
import com.kdt.reservation.room.Room;
import com.kdt.reservation.room.RoomGrade;

import java.time.LocalDateTime;
import java.util.List;

// 사용 API: PATCH /api/rooms/{roomId} (변경 전 이름: RoomUpdateResponse)
// 객실 수정 응답 (명세 8.2). 숙소 상세(6.2)의 객실 필드에 accommodationId 와 updatedAt 을 더한 모양이다.
public record UpdateRoomResponse(
        Long roomId,
        Long accommodationId,
        String name,
        String description,
        int price,
        RoomGrade grade,
        int standardCapacity,
        int maxCapacity,
        int extraPersonFee,
        @JsonProperty("isAvailable") boolean isAvailable,
        List<String> imageUrls,
        List<FeatureInfo> features,
        LocalDateTime updatedAt
) {

    public static UpdateRoomResponse of(Room room, List<String> imageUrls, List<FeatureInfo> features) {
        return new UpdateRoomResponse(
                room.getId(),
                room.getAccommodation().getId(),
                room.getName(),
                room.getDescription(),
                room.getPrice(),
                room.getGrade(),
                room.getStandard_capacity(),
                room.getMax_capacity(),
                room.getExtra_person_fee(),
                room.isAvailable(),
                imageUrls,
                features,
                room.getUpdated_at()
        );
    }
}
