package com.kdt.reservation.auth.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.kdt.reservation.auth.AuthService;
import com.kdt.reservation.auth.RefreshTokenCookieProvider;
import com.kdt.reservation.auth.dto.SocialLoginResult;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

// 소셜 로그인 성공 핸들러 테스트: 쿠키를 심고 프론트 콜백 주소로 보내는지
@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {

    private static final String FRONTEND = "http://localhost:5173";
    private static final Long USER_ID = 7L;

    @Mock
    private AuthService authService;

    private OAuth2LoginSuccessHandler handler;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        handler = new OAuth2LoginSuccessHandler(
                authService,
                new RefreshTokenCookieProvider(1209600, false, "Lax"),
                new OAuth2RedirectUrlProvider(FRONTEND));
        response = new MockHttpServletResponse();
    }

    @Test
    @DisplayName("기존 회원: refresh 쿠키를 심고 콜백 주소로 302")
    void success() throws Exception {
        given(authService.socialLogin(USER_ID, false)).willReturn(new SocialLoginResult(null, "refresh-token"));

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication(false));

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(FRONTEND + "/oauth/callback");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("refreshToken=refresh-token", "HttpOnly", "SameSite=Lax", "Path=/api/auth");
        assertThat(response.getContentAsString()).isEmpty();
    }

    @Test
    @DisplayName("신규 가입: 콜백 주소에 newUser=true 를 붙인다")
    void success_newUser() throws Exception {
        given(authService.socialLogin(USER_ID, true)).willReturn(new SocialLoginResult(null, "refresh-token"));

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication(true));

        assertThat(response.getRedirectedUrl()).isEqualTo(FRONTEND + "/oauth/callback?newUser=true");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("refreshToken=refresh-token");
    }

    @Test
    @DisplayName("토큰 발급에 실패하면 쿠키 없이 실패 주소로 302")
    void issueFails() throws Exception {
        given(authService.socialLogin(USER_ID, false)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication(false));

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(FRONTEND + "/oauth/callback?error=social_login_failed");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    private Authentication authentication(boolean newUser) {
        SocialLoginUser principal = new SocialLoginUser(USER_ID, newUser, Map.of(), List.of());
        return new TestingAuthenticationToken(principal, null);
    }
}
