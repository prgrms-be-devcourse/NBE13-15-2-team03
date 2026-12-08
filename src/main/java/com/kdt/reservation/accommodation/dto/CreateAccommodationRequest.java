package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.AccommodationType;
import com.kdt.reservation.accommodation.Region;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 사용 API: POST /api/accommodations (변경 전 이름: AccommodationCreateRequest)
// 숙소 등록 요청 (명세 7.2). 호스트는 요청으로 받지 않고 토큰의 회원으로 저장한다.
public record CreateAccommodationRequest(
        @NotBlank
        @Size(max = 50)
        String name,

        @Size(max = 255)
        String description,

        @NotNull
        AccommodationType type,

        @NotNull
        Region region,

        @NotBlank
        @Size(max = 255)
        String address,

        @NotBlank
        @Size(max = 255)
        String addressDetail,

        // 보낸 순서대로 저장하며 첫 번째가 대표 이미지다. 최대 10개
        @Size(max = 10)
        List<@NotBlank String> imageUrls,

        // 대상이 ACCOMMODATION 인 편의시설 id (6.4). 서비스에서 확인한다
        List<@NotNull Long> featureIds
) {
}
