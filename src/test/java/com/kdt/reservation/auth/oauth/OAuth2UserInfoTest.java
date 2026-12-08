package com.kdt.reservation.auth.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kdt.reservation.user.Provider;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

/**
 * 제공자별 사용자 정보 해석 테스트 (실제 카카오·구글 응답 모양을 Map 으로 흉내 냄)
 */
class OAuth2UserInfoTest {

    @Test
    @DisplayName("카카오 응답에서 고유번호와 안쪽의 닉네임을 꺼낸다")
    void kakao() {
        Map<String, Object> attributes = Map.of(
                "id", 1234567890L,
                "kakao_account", Map.of("profile", Map.of("nickname", "홍길동")));

        OAuth2UserInfo info = OAuth2UserInfo.of("kakao", attributes);

        assertThat(info.provider()).isEqualTo(Provider.KAKAO);
        assertThat(info.providerUserId()).isEqualTo("1234567890");
        assertThat(info.nickname()).isEqualTo("홍길동");
    }

    @Test
    @DisplayName("카카오 닉네임 동의를 안 했으면 닉네임은 null")
    void kakao_noNickname() {
        OAuth2UserInfo info = OAuth2UserInfo.of("kakao", Map.of("id", 1234567890L));

        assertThat(info.providerUserId()).isEqualTo("1234567890");
        assertThat(info.nickname()).isNull();
    }

    @Test
    @DisplayName("구글 응답에서 sub 와 name 을 꺼낸다")
    void google() {
        OAuth2UserInfo info = OAuth2UserInfo.of("google", Map.of("sub", "109876543210", "name", "김구글"));

        assertThat(info.provider()).isEqualTo(Provider.GOOGLE);
        assertThat(info.providerUserId()).isEqualTo("109876543210");
        assertThat(info.nickname()).isEqualTo("김구글");
    }

    @Test
    @DisplayName("고유번호가 없으면 로그인 실패 예외")
    void missingId() {
        assertThatThrownBy(() -> OAuth2UserInfo.of("kakao", Map.of()))
                .isInstanceOf(OAuth2AuthenticationException.class);
        assertThatThrownBy(() -> OAuth2UserInfo.of("google", Map.of("name", "이름만")))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    @DisplayName("지원하지 않는 제공자면 로그인 실패 예외")
    void unsupportedProvider() {
        assertThatThrownBy(() -> OAuth2UserInfo.of("naver", Map.of("id", "1")))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }
}