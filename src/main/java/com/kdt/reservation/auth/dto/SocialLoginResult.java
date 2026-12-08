package com.kdt.reservation.auth.dto;

/**
 * 서비스 → 성공 핸들러 전달용 (응답으로 직접 나가지 않음)
 * response: 응답 본문 / refreshToken: 쿠키에 담을 값
 */
public record SocialLoginResult(SocialLoginResponse response, String refreshToken) {
}