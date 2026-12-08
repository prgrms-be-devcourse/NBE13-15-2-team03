package com.kdt.reservation.review;

import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.review.dto.CreateReviewRequest;
import com.kdt.reservation.review.dto.CreateReviewResponse;
import com.kdt.reservation.review.dto.MyReviewResponse;
import com.kdt.reservation.review.dto.UpdateReviewRequest;
import com.kdt.reservation.review.dto.UpdateReviewResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping
    public ApiResponse<CreateReviewResponse> createReview(
            @Valid @RequestBody CreateReviewRequest request,
            @AuthenticationPrincipal Long userId
    ) {
        return ApiResponse.created(this.reviewService.createReview(userId, request));
    }

    @GetMapping("/me")
    public ApiResponse<PageResponse<MyReviewResponse>> getMyReviews(
            Pageable pageable,
            @AuthenticationPrincipal Long userId
    ) {
        return ApiResponse.page(this.reviewService.getMyReviews(userId, pageable));
    }

    @PatchMapping("/{id}")
    public ApiResponse<UpdateReviewResponse> updateReview(
            @PathVariable Long id,
            @Valid @RequestBody UpdateReviewRequest request,
            @AuthenticationPrincipal Long userId
    ) {
        return ApiResponse.success(this.reviewService.updateReview(userId, id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteReview(
            @PathVariable Long id,
            @AuthenticationPrincipal Long userId
    ) {
        this.reviewService.deleteReview(userId, id);
        return ApiResponse.success();
    }
}
