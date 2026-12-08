package com.kdt.reservation.auth.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// 소셜 로그인 후 돌려보낼 프론트 주소 테스트
class OAuth2RedirectUrlProviderTest {

    private final OAuth2RedirectUrlProvider provider = new OAuth2RedirectUrlProvider("http://localhost:5173");

    @Test
    @DisplayName("기존 회원은 쿼리 없이 콜백 주소로 보낸다")
    void success() {
        assertThat(provider.success(false)).isEqualTo("http://localhost:5173/oauth/callback");
    }

    @Test
    @DisplayName("신규 가입이면 newUser=true 를 붙인다")
    void success_newUser() {
        assertThat(provider.success(true)).isEqualTo("http://localhost:5173/oauth/callback?newUser=true");
    }

    @Test
    @DisplayName("실패하면 error 쿼리를 붙인다")
    void failure() {
        assertThat(provider.failure())
                .isEqualTo("http://localhost:5173/oauth/callback?error=social_login_failed");
    }
}
