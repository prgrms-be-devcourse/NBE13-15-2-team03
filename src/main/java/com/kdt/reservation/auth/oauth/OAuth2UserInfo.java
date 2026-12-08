package com.kdt.reservation.auth.oauth;

import com.kdt.reservation.user.Provider;
import java.util.Map;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

/**
 * 제공자별로 다른 사용자 정보 응답을 같은 모양으로 맞춘다
 *
 * @param provider       KAKAO / GOOGLE
 * @param providerUserId 제공자가 발급한 사용자 고유번호 (카카오 id, 구글 sub)
 * @param nickname       제공자가 준 닉네임/이름 (없을 수 있음)
 */
public record OAuth2UserInfo(Provider provider, String providerUserId, String nickname) {

    /**
     * 바꿔진 map 에서 필요한 값을 꺼내는 메소드
     * @param registrationId application.yaml 의 registration 이름 ("kakao" / "google")
     * @param attributes     제공자가 준 사용자 정보 (JSON 을 Map 으로 바꾼 것)
     */
    public static OAuth2UserInfo of(String registrationId, Map<String, Object> attributes) {
        return switch (registrationId) {
            case "kakao" -> ofKakao(attributes);
            case "google" -> ofGoogle(attributes);
            default -> throw new OAuth2AuthenticationException(
                    new OAuth2Error("unsupported_provider"), "지원하지 않는 소셜 로그인입니다: " + registrationId);
        };
    }

    /**
     * 카카오: 고유번호는 맨 바깥 "id", 닉네임은 kakao_account → profile → nickname 안쪽에 있다
     * Map 안의 Map 이라 꺼낼 때 형변환이 필요해서 경고를 끈다
     */
    @SuppressWarnings("unchecked")
    private static OAuth2UserInfo ofKakao(Map<String, Object> attributes) {
        Object id = attributes.get("id");
        if (id == null) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info"), "카카오 사용자 고유번호가 없습니다.");
        }

        // 동의를 안 했거나 칸이 없으면 빈 Map 으로 대신해서 NullPointerException 을 막는다
        Map<String, Object> account = (Map<String, Object>) attributes.getOrDefault("kakao_account", Map.of());
        Map<String, Object> profile = (Map<String, Object>) account.getOrDefault("profile", Map.of());

        return new OAuth2UserInfo(Provider.KAKAO, String.valueOf(id), (String) profile.get("nickname"));
    }

    /** 구글: 고유번호는 "sub", 이름은 "name" (scope 가 profile 이라 이메일은 없음) */
    private static OAuth2UserInfo ofGoogle(Map<String, Object> attributes) {
        Object sub = attributes.get("sub");
        if (sub == null) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info"), "구글 사용자 고유번호가 없습니다.");
        }
        return new OAuth2UserInfo(Provider.GOOGLE, String.valueOf(sub), (String) attributes.get("name"));
    }
}