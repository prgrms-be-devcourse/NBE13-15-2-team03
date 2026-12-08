package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.AccommodationType;
import com.kdt.reservation.accommodation.Region;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// 사용 API: PATCH /api/accommodations/{id} (변경 전 이름: AccommodationUpdateRequest)
// 숙소 수정 요청 (명세 7.3)
// 모든 필드가 선택이다. 보내지 않은 필드는 null 로 들어오고 null 은 "수정 안 함"이다.
// 검증 어노테이션은 값이 null 이면 검사하지 않으므로 보낸 필드만 검사된다.
// "1개 이상은 보내야 한다"는 규칙은 서비스에서 isEmpty() 로 검사한다.
public record UpdateAccommodationRequest(
        // 보낸다면 공백만으로는 안 된다. (?s) 는 줄바꿈이 섞여도 검사되게 하는 옵션이다
        @Size(max = 50)
        @Pattern(regexp = "(?s).*\\S.*", message = "공백만 입력할 수 없습니다.")
        String name,

        @Size(max = 255)
        String description,

        AccommodationType type,

        Region region,

        @Size(max = 255)
        @Pattern(regexp = "(?s).*\\S.*", message = "공백만 입력할 수 없습니다.")
        String address,

        @Size(max = 255)
        @Pattern(regexp = "(?s).*\\S.*", message = "공백만 입력할 수 없습니다.")
        String addressDetail,

        // 보내면 기존 이미지 전체를 이 목록으로 교체한다. 빈 배열이면 모두 지운다
        @Size(max = 10)
        List<@NotBlank String> imageUrls,

        // 보내면 기존 편의시설 전체를 이 목록으로 교체한다. 빈 배열이면 모두 지운다
        List<@NotNull Long> featureIds
) {

    // 보낸 필드가 하나도 없는지
    public boolean isEmpty() {
        return name == null && description == null && type == null && region == null
                && address == null && addressDetail == null && imageUrls == null && featureIds == null;
    }
}
