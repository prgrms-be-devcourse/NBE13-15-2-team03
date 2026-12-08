package com.kdt.reservation.auth.oauth;

import java.util.Collection;
import java.util.Map;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * 소셜 로그인 결과 (CustomOAuth2UserService → OAuth2LoginSuccessHandler 전달용)
 *
 * 스프링은 loadUser() 가 돌려준 OAuth2User 를 성공 핸들러의 authentication.getPrincipal() 로 넘겨준다.
 * 그래서 OAuth2User 를 구현하면서 우리에게 필요한 값(회원 번호, 신규 가입 여부)을 같이 담는다.
 */
@Getter
public class SocialLoginUser implements OAuth2User {

    private final Long userId;        // 우리 서비스의 회원 번호
    private final boolean newUser;    // 이번 로그인으로 가입했으면 true (getter 이름은 isNewUser())
    private final Map<String, Object> attributes;                      // 제공자가 준 원본 정보
    private final Collection<? extends GrantedAuthority> authorities;  // ROLE_GUEST 등

    public SocialLoginUser(Long userId, boolean newUser, Map<String, Object> attributes,
                           Collection<? extends GrantedAuthority> authorities) {
        this.userId = userId;
        this.newUser = newUser;
        this.attributes = attributes;
        this.authorities = authorities;
    }

    /** OAuth2User 규칙상 필요한 "사용자 이름". 우리 회원 번호를 문자열로 돌려준다 */
    @Override
    public String getName() {
        return String.valueOf(userId);
    }
}