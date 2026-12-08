package com.kdt.reservation.room.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kdt.reservation.room.RoomGrade;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// 사용 API: PATCH /api/rooms/{roomId} (변경 전 이름: RoomUpdateRequest)
// 객실 수정 요청 (명세 8.2)
// 모든 필드가 선택이다. 보내지 않은 필드는 null 로 들어오고 null 은 "수정 안 함"이다.
// "1개 이상은 보내야 한다"는 규칙은 서비스에서 isEmpty() 로 검사한다.
public record UpdateRoomRequest(
        // 보낸다면 공백만으로는 안 된다
        @Size(max = 50)
        @Pattern(regexp = "(?s).*\\S.*", message = "공백만 입력할 수 없습니다.")
        String name,

        @Size(max = 255)
        String description,

        @Min(0)
        Integer price,

        RoomGrade grade,

        @Min(1)
        Integer standardCapacity,

        // 수정 후의 기준 인원 이상이어야 한다. 서비스에서 확인한다
        Integer maxCapacity,

        @Min(0)
        Integer extraPersonFee,

        // false 로 보내면 판매 중지다
        @JsonProperty("isAvailable")
        Boolean isAvailable,

        // 보내면 기존 이미지 전체를 이 목록으로 교체한다. 빈 배열이면 모두 지운다
        @Size(max = 10)
        List<@NotBlank String> imageUrls,

        // 보내면 기존 편의시설 전체를 이 목록으로 교체한다. 빈 배열이면 모두 지운다
        List<@NotNull Long> featureIds
) {

    // 보낸 필드가 하나도 없는지
    public boolean isEmpty() {
        return name == null && description == null && price == null && grade == null
                && standardCapacity == null && maxCapacity == null && extraPersonFee == null
                && isAvailable == null && imageUrls == null && featureIds == null;
    }
}
