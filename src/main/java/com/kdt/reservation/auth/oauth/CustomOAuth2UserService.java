package com.kdt.reservation.auth.oauth;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/**
 * 소셜 로그인 2단계: 제공자에게서 받은 사용자 정보로 우리 회원을 찾거나 만든다
 *
 * DefaultOAuth2UserService 는 스프링이 제공하는 기본 구현이다.
 * super.loadUser() 가 "카카오에 사용자 정보 요청 → 응답 받기"까지 해 주고,
 * 우리는 그 결과로 회원 처리만 덧붙인다.
 */
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final SocialAccountService socialAccountService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        // 1. 제공자에게서 사용자 정보 받아오기 (스프링 기본 동작)
        OAuth2User oAuth2User = super.loadUser(userRequest);

        // 2. 어느 제공자인지 ("kakao" / "google") + 우리 모양으로 정리
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        OAuth2UserInfo userInfo = OAuth2UserInfo.of(registrationId, oAuth2User.getAttributes());

        // 3. 우리 회원 찾기/만들기
        SocialAccountService.Result result = socialAccountService.findOrCreate(userInfo);

        // 4. 성공 핸들러로 넘길 상자
        return new SocialLoginUser(
                result.userId(),
                result.newUser(),
                oAuth2User.getAttributes(),
                List.of(new SimpleGrantedAuthority("ROLE_" + result.role().name())));
    }
}