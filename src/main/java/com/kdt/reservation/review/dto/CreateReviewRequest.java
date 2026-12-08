package com.kdt.reservation.review.dto;

import jakarta.validation.constraints.*;

import java.util.List;

public record CreateReviewRequest(
        @NotNull
        Long reservationId,

        @NotNull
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
}
