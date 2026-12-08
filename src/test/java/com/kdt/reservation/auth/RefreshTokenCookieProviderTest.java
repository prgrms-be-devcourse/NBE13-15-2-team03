package com.kdt.reservation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

// Refresh 쿠키 설정 테스트: SameSite·Secure 가 설정값대로 붙는지, 잘못된 조합은 막는지
class RefreshTokenCookieProviderTest {

    private static final long MAX_AGE = 1209600;

    @Test
    @DisplayName("설정한 SameSite 와 Secure 로 쿠키를 만든다")
    void create() {
        RefreshTokenCookieProvider provider = new RefreshTokenCookieProvider(MAX_AGE, false, "Lax");

        ResponseCookie cookie = provider.create("refresh-token");

        assertThat(cookie.getName()).isEqualTo("refreshToken");
        assertThat(cookie.getValue()).isEqualTo("refresh-token");
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
        assertThat(cookie.isSecure()).isFalse();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getMaxAge().getSeconds()).isEqualTo(MAX_AGE);
    }

    @Test
    @DisplayName("SameSite=None 은 Secure 와 함께 쓸 수 있다")
    void create_noneWithSecure() {
        RefreshTokenCookieProvider provider = new RefreshTokenCookieProvider(MAX_AGE, true, "None");

        ResponseCookie cookie = provider.create("refresh-token");

        assertThat(cookie.getSameSite()).isEqualTo("None");
        assertThat(cookie.isSecure()).isTrue();
    }

    @Test
    @DisplayName("삭제 쿠키도 생성 때와 같은 SameSite·Secure·Path 를 쓴다")
    void expire() {
        RefreshTokenCookieProvider provider = new RefreshTokenCookieProvider(MAX_AGE, true, "None");

        ResponseCookie cookie = provider.expire();

        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getMaxAge().getSeconds()).isZero();
        assertThat(cookie.getSameSite()).isEqualTo("None");
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
    }

    @Test
    @DisplayName("SameSite 가 Strict, Lax, None 이 아니면 만들 수 없다")
    void invalidSameSite() {
        assertThatThrownBy(() -> new RefreshTokenCookieProvider(MAX_AGE, true, "none"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("none");
        assertThatThrownBy(() -> new RefreshTokenCookieProvider(MAX_AGE, false, ""))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("SameSite=None 인데 Secure 가 꺼져 있으면 만들 수 없다")
    void noneWithoutSecure() {
        assertThatThrownBy(() -> new RefreshTokenCookieProvider(MAX_AGE, false, "None"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cookie-secure");
    }
}
