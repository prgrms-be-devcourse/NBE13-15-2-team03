package com.kdt.reservation.auth.dto;

/**
 * 소셜 로그인 응답 본문 (api-spec 4.2: 3.2 로그인 응답 + isNewUser, profileCompleted)
 * refresh 토큰은 일반 로그인처럼 쿠키로 보낸다
 */
public record SocialLoginResponse(
        String tokenType,
        String accessToken,
        long accessTokenExpiresIn,
        LoginResponse.UserInfo user,
        boolean isNewUser,          // 이번 로그인으로 가입했으면 true
        boolean profileCompleted    // 전화번호·생년월일이 모두 임시 값이 아니면 true. false 면 5.2 로 채우게 함
) {
}