package com.kdt.reservation.review.dto;

import jakarta.validation.constraints.*;

import java.util.List;

public record UpdateReviewRequest(
        @Min(1)
        @Max(5)
        Integer rating,

        @Size(max = 100)
        @Pattern(regexp = ReviewValidation.NOT_BLANK_IF_PRESENT, message = ReviewValidation.MSG_BLANK_NOT_ALLOWED)
        String title,

        @Size(max = 2000)
        @Pattern(regexp = ReviewValidation.NOT_BLANK_IF_PRESENT, message = ReviewValidation.MSG_BLANK_NOT_ALLOWED)
        String body,

        @Size(max = 5)
        List<@NotBlank String> imageUrls
) {
    public boolean isEmpty() {
        return rating == null && title == null && body == null && imageUrls == null;
    }
}
