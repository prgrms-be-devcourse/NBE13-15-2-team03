package com.kdt.reservation.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.kdt.reservation.auth.AccessTokenRevocationStore;
import com.kdt.reservation.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 필터 단위 테스트: 토큰을 읽어 보관함에 넣는지, 취소된 토큰은 넣지 않는지
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-key-for-jwt-filter-unit-test-0123456789";

    @Mock
    private AccessTokenRevocationStore revocationStore;

    private JwtProvider jwtProvider;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtProvider = new JwtProvider(SECRET, 1800, 1209600);
        filter = new JwtAuthenticationFilter(jwtProvider, revocationStore);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private Authentication runFilter(MockHttpServletRequest request) throws Exception {
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    @DisplayName("정상 토큰이고 취소되지 않았으면 보관함에 회원번호를 넣는다")
    void validToken() throws Exception {
        given(revocationStore.isRevoked(eq(7L), anyLong())).willReturn(false);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtProvider.createAccessToken(7L, Role.GUEST));

        Authentication authentication = runFilter(request);

        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(7L);
    }

    @Test
    @DisplayName("로그아웃 등으로 취소된 토큰이면 보관함에 넣지 않는다 (뒤에서 401)")
    void revokedToken() throws Exception {
        given(revocationStore.isRevoked(eq(7L), anyLong())).willReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtProvider.createAccessToken(7L, Role.GUEST));

        assertThat(runFilter(request)).isNull();
    }

    @Test
    @DisplayName("토큰이 없으면 Redis 를 조회하지 않고 그냥 통과")
    void noToken() throws Exception {
        assertThat(runFilter(new MockHttpServletRequest())).isNull();

        verify(revocationStore, never()).isRevoked(anyLong(), anyLong());
    }
}