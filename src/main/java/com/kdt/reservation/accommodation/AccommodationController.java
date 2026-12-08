package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse;
import com.kdt.reservation.accommodation.dto.AccommodationReviewListResponse;
import com.kdt.reservation.accommodation.dto.AccommodationSearchCondition;
import com.kdt.reservation.accommodation.dto.AccommodationSummaryResponse;
import com.kdt.reservation.accommodation.dto.CreateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.CreateAccommodationResponse;
import com.kdt.reservation.accommodation.dto.MyAccommodationResponse;
import com.kdt.reservation.accommodation.dto.ReservedRooms;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationResponse;
import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.review.ReviewService;
import com.kdt.reservation.review.ReviewSort;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;


@RestController
@RequestMapping("/api/accommodations")
@RequiredArgsConstructor
public class AccommodationController {
    private final AccommodationService accommodationService;
    private final ReviewService reviewService;

    @GetMapping("/{id}/reviews")
    public ApiResponse<AccommodationReviewListResponse> getAccommodationReviews(
            @PathVariable Long id,
            @RequestParam(defaultValue = "LATEST") ReviewSort sort,
            Pageable pageable
    ) {
        return ApiResponse.success(this.reviewService.getAccommodationReviews(id, sort, pageable));
    }

    /**
     * 숙소 상세 조회. GET /api/accommodations/{id} (명세 6.2, 권한: 공개)
     *
     * [@GetMapping("/{id}") 를 쓴 이유]
     * 조회는 HTTP 의 GET 방식으로 받는다. 위의 공통 앞부분과 합쳐져
     * 최종 주소는 /api/accommodations/{id} 가 된다. {id} 자리에는 숙소 번호가 온다. (예: /api/accommodations/1)
     *
     * [@PathVariable 을 쓴 이유]
     * 주소의 {id} 자리에 들어온 값을 아래 Long id 변수에 넣어 달라는 표시다.
     * 숫자가 아닌 값(예: /api/accommodations/abc)이 오면 공통 예외 처리기가 400 으로 응답한다.
     *
     * [반환 타입이 ApiResponse 인 이유]
     * 팀의 모든 성공 응답은 { "status": 200, "data": ... } 모양으로 통일한다. (공통 응답 포맷, PR #26)
     * ApiResponse.success(값) 을 쓰면 그 모양으로 감싸지고 HTTP 상태 코드도 200 으로 나간다.
     */
    @GetMapping("/{id}")
    public ApiResponse<AccommodationDetailResponse> getDetail(@PathVariable Long id) {
        return ApiResponse.success(accommodationService.getDetail(id));
    }

    // 숙소 목록 조회·필터링. GET /api/accommodations (명세 6.1, 권한: 공개)
    // 조건은 모두 선택 값이다. 형식이 틀리거나 범위를 벗어난 값은 공통 예외 처리기가 400 INVALID_INPUT 으로 응답한다.
    // page, size 는 Pageable 로 받는다. (기본 0, 20 / 최대 100: PageableConfig)
    @GetMapping
    public ApiResponse<PageResponse<AccommodationSummaryResponse>> getList(
            @RequestParam(required = false) String region,
            @RequestParam(required = false) AccommodationType type,
            @RequestParam(required = false) List<Long> featureIds,
            @RequestParam(required = false) @Min(0) Integer minPrice,
            @RequestParam(required = false) @Min(0) Integer maxPrice,
            @RequestParam(required = false) @Min(1) Integer guestCount,
            @RequestParam(required = false) LocalDate checkIn,
            @RequestParam(required = false) LocalDate checkOut,
            @RequestParam(defaultValue = "LATEST") AccommodationSort sort,
            Pageable pageable
    ) {
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                region, type, featureIds, minPrice, maxPrice, guestCount, checkIn, checkOut, sort);
        return ApiResponse.page(accommodationService.getList(condition, pageable));
    }

    //객실별 예약 불가 날짜 조회. GET /api/accommodations/{id}/reserved-dates
    @GetMapping("/{id}/reserved-dates")
    public ApiResponse<ReservedRooms> getReservedList(
            @PathVariable("id") Long accommodationId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Long roomId
    ){
        return this.accommodationService.getReservedList(accommodationId,from,to,roomId);
    }
    // 내 숙소 목록. GET /api/accommodations/me (명세 7.1, 권한: HOST)
    // "/me" 는 고정 경로라 "/{id}" 보다 먼저 매칭된다.
    @GetMapping("/me")
    public ApiResponse<PageResponse<MyAccommodationResponse>> getMyList(@AuthenticationPrincipal Long userId,
                                                                       Pageable pageable) {
        return ApiResponse.page(accommodationService.getMyList(userId, pageable));
    }

    // 숙소 등록. POST /api/accommodations (명세 7.2, 권한: HOST)
    @PostMapping
    public ApiResponse<CreateAccommodationResponse> create(@AuthenticationPrincipal Long userId,
                                                           @Valid @RequestBody CreateAccommodationRequest request) {
        return ApiResponse.created(accommodationService.create(userId, request));
    }

    // 숙소 수정. PATCH /api/accommodations/{id} (명세 7.3, 권한: HOST 본인)
    @PatchMapping("/{id}")
    public ApiResponse<UpdateAccommodationResponse> update(@AuthenticationPrincipal Long userId,
                                                           @PathVariable Long id,
                                                           @Valid @RequestBody UpdateAccommodationRequest request) {
        return ApiResponse.success(accommodationService.update(userId, id, request));
    }

    // 숙소 삭제. DELETE /api/accommodations/{id} (명세 7.4, 권한: HOST 본인)
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        accommodationService.delete(userId, id);
        return ApiResponse.success();
    }
}
