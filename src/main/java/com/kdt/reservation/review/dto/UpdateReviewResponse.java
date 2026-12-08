package com.kdt.reservation.review.dto;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.review.Review;
import com.kdt.reservation.review.ReviewImage;

import java.time.LocalDateTime;
import java.util.List;

public record UpdateReviewResponse(
        long reviewId,
        long reservationId,
        AccommodationSummary accommodation,
        int rating,
        String title,
        String body,
        List<String> imageUrls,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public record AccommodationSummary(long accommodationId, String name) {
    }

    public static UpdateReviewResponse from(Review review) {
        Accommodation accommodation = review.getAccommodation();
        List<String> imageUrls = review.getImages().stream().map(ReviewImage::getUrl).toList();
        return new UpdateReviewResponse(
                review.getId(),
                review.getReservation().getId(),
                new AccommodationSummary(accommodation.getId(), accommodation.getName()),
                review.getRating(),
                review.getTitle(),
                review.getBody(),
                imageUrls,
                review.getCreated_at(),
                review.getUpdated_at()
        );
    }
}
