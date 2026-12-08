package com.kdt.reservation.room.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kdt.reservation.room.RoomGrade;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 사용 API: POST /api/accommodations/{id}/rooms (변경 전 이름: RoomCreateRequest)
// 객실 등록 요청 (명세 8.1). 숙소는 요청 본문이 아니라 주소의 숙소 id 로 정한다.
public record CreateRoomRequest(
        @NotBlank
        @Size(max = 50)
        String name,

        @Size(max = 255)
        String description,

        // 1박 가격
        @NotNull
        @Min(0)
        Integer price,

        @NotNull
        RoomGrade grade,

        @NotNull
        @Min(1)
        Integer standardCapacity,

        // 기준 인원 이상이어야 한다. 서비스에서 확인한다
        @NotNull
        Integer maxCapacity,

        // 보내지 않으면 0
        @Min(0)
        Integer extraPersonFee,

        // 보내지 않으면 true(판매 중). JSON 이름을 isAvailable 로 맞추려고 @JsonProperty 를 붙였다
        @JsonProperty("isAvailable")
        Boolean isAvailable,

        // 보낸 순서대로 저장하며 첫 번째가 대표 이미지다. 최대 10개
        @Size(max = 10)
        List<@NotBlank String> imageUrls,

        // 대상이 ROOM 인 편의시설 id (6.4). 서비스에서 확인한다
        List<@NotNull Long> featureIds
) {
}
