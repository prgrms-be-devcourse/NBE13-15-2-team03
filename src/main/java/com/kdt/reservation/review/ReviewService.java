package com.kdt.reservation.review;

import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.accommodation.dto.AccommodationReviewListResponse;
import com.kdt.reservation.accommodation.dto.AccommodationReviewResponse;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationService;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.review.dto.CreateReviewRequest;
import com.kdt.reservation.review.dto.CreateReviewResponse;
import com.kdt.reservation.review.dto.MyReviewResponse;
import com.kdt.reservation.review.dto.UpdateReviewRequest;
import com.kdt.reservation.review.dto.UpdateReviewResponse;
import com.kdt.reservation.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final AccommodationRepository accommodationRepository;
    private final UserService userService;
    private final ReservationService reservationService;


    @Transactional(readOnly = true)
    public AccommodationReviewListResponse getAccommodationReviews(Long accommodationId, ReviewSort sort, Pageable pageable) {
        if (!this.accommodationRepository.existsActiveById(accommodationId)) {
            throw new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND);
        }

        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort.toSort());
        Page<Review> page = this.reviewRepository.findByAccommodationId(accommodationId, sorted);
        PageResponse<AccommodationReviewResponse> reviews = PageResponse.from(page, AccommodationReviewResponse::from);
        Double average = this.reviewRepository.findAverageRatingByAccommodationId(accommodationId);
        double averageRating = average == null ? 0.0 : Math.round(average * 10) / 10.0;
        return AccommodationReviewListResponse.of(reviews, averageRating);
    }

    // 숙소 id 목록으로 숙소별 리뷰 수와 평균 평점을 조회한다
    @Transactional(readOnly = true)
    public Map<Long, ReviewSummary> getReviewSummaries(List<Long> accommodationIds) {
        if (accommodationIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, ReviewSummary> summaries = new HashMap<>();
        this.reviewRepository.findSummariesByAccommodationIds(accommodationIds)
                .forEach(summary -> summaries.put(summary.accommodationId(), summary));
        accommodationIds.forEach(id -> summaries.putIfAbsent(id, ReviewSummary.empty(id)));
        return summaries;
    }

    // 숙소 하나의 리뷰 수와 평균 평점을 조회한다
    @Transactional(readOnly = true)
    public ReviewSummary getReviewSummary(Long accommodationId) {
        return this.getReviewSummaries(List.of(accommodationId)).get(accommodationId);
    }

    @Transactional
    public CreateReviewResponse createReview(Long userId, CreateReviewRequest request) {
        this.userService.findActiveUser(userId);

        Reservation reservation = this.reservationService.getOrThrow(request.reservationId());

        if (!reservation.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.RESERVATION_ACCESS_DENIED);
        }

        if (!reservation.getStatus().equals(ReservationStatus.CONFIRMED)
                || reservation.getCheck_out_date().isAfter(LocalDate.now())) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ALLOWED);
        }

        if (this.reviewRepository.existsByReservationId(reservation.getId())) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }

        Review review = Review.from(reservation, request);

        try {
            this.reviewRepository.saveAndFlush(review);
        } catch (DataIntegrityViolationException ignore) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }
        return new CreateReviewResponse(review.getId());
    }

    @Transactional(readOnly = true)
    public Page<MyReviewResponse> getMyReviews(Long userId, Pageable pageable) {
        this.userService.findActiveUser(userId);

        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ReviewSort.LATEST.toSort());
        return this.reviewRepository.findByUserId(userId, sorted).map(MyReviewResponse::from);
    }

    @Transactional
    public UpdateReviewResponse updateReview(Long userId, Long reviewId, UpdateReviewRequest request) {
        if (request.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        this.userService.findActiveUser(userId);

        Review review = this.getMyReview(userId, reviewId);
        review.update(request.rating(), request.title(), request.body(), request.imageUrls());

        this.reviewRepository.saveAndFlush(review);
        return UpdateReviewResponse.from(review);
    }

    @Transactional
    public void deleteReview(Long userId, Long reviewId) {
        this.userService.findActiveUser(userId);

        Review review = this.getMyReview(userId, reviewId);
        review.delete();
    }

    private Review getMyReview(Long userId, Long reviewId) {
        Review review = this.reviewRepository.findActiveById(reviewId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));

        if (!review.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_REVIEW_AUTHOR);
        }
        return review;
    }
}
