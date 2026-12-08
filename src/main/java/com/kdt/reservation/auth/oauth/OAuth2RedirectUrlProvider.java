package com.kdt.reservation.auth.oauth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// 소셜 로그인이 끝난 뒤 돌려보낼 프론트 주소를 만든다
@Component
public class OAuth2RedirectUrlProvider {

    private static final String CALLBACK_PATH = "/oauth/callback";
    private static final String NEW_USER_QUERY = "?newUser=true";
    private static final String FAILURE_QUERY = "?error=social_login_failed";

    private final String frontendUrl;

    public OAuth2RedirectUrlProvider(@Value("${kdt.frontend.url}") String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    // 성공: 신규 가입이면 newUser=true 를 붙인다
    public String success(boolean newUser) {
        return frontendUrl + CALLBACK_PATH + (newUser ? NEW_USER_QUERY : "");
    }

    // 실패: 이유는 구분하지 않는다
    public String failure() {
        return frontendUrl + CALLBACK_PATH + FAILURE_QUERY;
    }
}
