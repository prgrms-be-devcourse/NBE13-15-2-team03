package com.kdt.reservation.review.dto;

final class ReviewValidation {
    static final String NOT_BLANK_IF_PRESENT = "(?s).*\\S.*";
    static final String MSG_BLANK_NOT_ALLOWED = "공백만 입력할 수 없습니다.";

    private ReviewValidation() {
    }
}
