package com.kdt.reservation.auth.oauth;

import com.kdt.reservation.auth.AuthService;
import com.kdt.reservation.auth.RefreshTokenCookieProvider;
import com.kdt.reservation.auth.dto.SocialLoginResult;
import com.kdt.reservation.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * 소셜 로그인 3단계: 성공하면 우리 JWT 를 발급한다 (api-spec 4.2)
 * refresh 토큰을 쿠키에 담고 프론트 콜백 주소로 리다이렉트한다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final RefreshTokenCookieProvider cookieProvider;
    private final OAuth2RedirectUrlProvider redirectUrlProvider;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        // loadUser() 가 돌려준 상자를 꺼낸다
        SocialLoginUser loginUser = (SocialLoginUser) authentication.getPrincipal();

        try {
            SocialLoginResult result = authService.socialLogin(loginUser.getUserId(), loginUser.isNewUser());
            response.addHeader(HttpHeaders.SET_COOKIE, cookieProvider.create(result.refreshToken()).toString());
            response.sendRedirect(redirectUrlProvider.success(loginUser.isNewUser()));
        } catch (BusinessException e) {
            // 기존 에러 응답 -> 실패 쿼리를 담아 리다이렉트
            // 서버 입장에서 로그인 실패가 기록되지 않는다 -> 로그 추가
            log.warn("소셜 로그인 실패: {}", e.getMessage());
            response.sendRedirect(redirectUrlProvider.failure());
        }
    }
}