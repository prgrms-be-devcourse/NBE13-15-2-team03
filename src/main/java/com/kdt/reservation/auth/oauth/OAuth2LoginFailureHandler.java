package com.kdt.reservation.auth.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * 소셜 로그인 실패 (api-spec 4.2: 제공자 인증 실패, 동의 취소, 탈퇴 계정 → 실패 쿼리를 담아 리다이렉트 응답)
 * 실패 이유는 응답에 자세히 안 쓰고 서버 로그에만 남긴다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final OAuth2RedirectUrlProvider redirectUrlProvider;

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        log.warn("소셜 로그인 실패: {}", exception.getMessage());
        response.sendRedirect(redirectUrlProvider.failure());
    }
}