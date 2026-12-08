package com.kdt.reservation.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kdt.reservation.auth.RefreshTokenCookieProvider;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.user.dto.ChangePasswordRequest;
import com.kdt.reservation.user.dto.GetUserResponse;
import com.kdt.reservation.user.dto.UpdateUserRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * UserController 테스트 (내 정보 조회, 수정, 비밀번호 변경, 탈퇴)
 *
 * addFilters = false 로 시큐리티 필터를 껐기 때문에, 보관함에 회원을 테스트가 직접 넣는다 (@BeforeEach)
 * @Import: 컨트롤러가 쿠키 도구를 쓰는데 @WebMvcTest 는 그걸 자동으로 안 띄워서 직접 넣는다
 */
@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(RefreshTokenCookieProvider.class)                         // ★
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private static final UsernamePasswordAuthenticationToken LOGIN_USER_1 =
            new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));

    private static GetUserResponse sampleResponse(String nickname, String phone) {
        return new GetUserResponse(
                1L, "traveler01", "김여행", nickname, phone,
                LocalDate.of(1998, 5, 17), Role.GUEST, List.of(),
                LocalDateTime.of(2026, 11, 25, 9, 0));
    }

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_USER_1);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    // ===== 내 정보 조회 =====

    @Test
    @DisplayName("내 정보 조회 성공 시 200과 회원 정보를 돌려준다")
    void getMe_success() throws Exception {
        given(userService.getMe(1L)).willReturn(sampleResponse("여행자", "01012345678"));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.loginId").value("traveler01"))
                .andExpect(jsonPath("$.data.role").value("GUEST"))
                .andExpect(jsonPath("$.data.socialProviders").isEmpty())
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("토큰 속 회원이 없거나 탈퇴했으면 401을 돌려준다")
    void getMe_userNotFound() throws Exception {
        given(userService.getMe(1L)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    // ===== 내 정보 수정 =====

    @Test
    @DisplayName("내 정보 수정 성공 시 200과 수정된 정보를 돌려준다")
    void updateMe_success() throws Exception {
        given(userService.updateMe(eq(1L), any(UpdateUserRequest.class)))
                .willReturn(sampleResponse("새닉네임", "01012345678"));

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nickname": "새닉네임" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("새닉네임"));
    }

    @Test
    @DisplayName("전화번호가 다른 회원과 중복이면 409를 돌려준다")
    void updateMe_duplicatePhone() throws Exception {
        given(userService.updateMe(eq(1L), any(UpdateUserRequest.class)))
                .willThrow(new BusinessException(ErrorCode.DUPLICATE_PHONE));

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "phone": "01033334444" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_PHONE"));
    }

    @Test
    @DisplayName("전화번호 형식이 틀리면 400을 돌려주고 서비스를 부르지 않는다")
    void updateMe_invalidPhone() throws Exception {
        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "phone": "010-1234" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(userService, never()).updateMe(any(), any());
    }

    // ===== 비밀번호 변경 =====

    @Test
    @DisplayName("비밀번호 변경 성공 시 200을 돌려준다")
    void changePassword_success() throws Exception {
        mockMvc.perform(patch("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "currentPassword": "pass1234word", "newPassword": "newpass1234" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));

        verify(userService).changePassword(eq(1L), any(ChangePasswordRequest.class));
    }

    @Test
    @DisplayName("현재 비밀번호가 틀리면 400 PASSWORD_MISMATCH를 돌려준다")
    void changePassword_mismatch() throws Exception {
        willThrow(new BusinessException(ErrorCode.PASSWORD_MISMATCH))
                .given(userService).changePassword(eq(1L), any(ChangePasswordRequest.class));

        mockMvc.perform(patch("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "currentPassword": "wrong1234", "newPassword": "newpass1234" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PASSWORD_MISMATCH"));
    }

    @Test
    @DisplayName("소셜 전용 계정이면 400 PASSWORD_NOT_SET을 돌려준다")
    void changePassword_notSet() throws Exception {
        willThrow(new BusinessException(ErrorCode.PASSWORD_NOT_SET))
                .given(userService).changePassword(eq(1L), any(ChangePasswordRequest.class));

        mockMvc.perform(patch("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "currentPassword": "anything1", "newPassword": "newpass1234" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PASSWORD_NOT_SET"));
    }

    @Test
    @DisplayName("새 비밀번호에 숫자가 없으면 400을 돌려주고 서비스를 부르지 않는다")
    void changePassword_invalidNewPassword() throws Exception {
        mockMvc.perform(patch("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "currentPassword": "pass1234word", "newPassword": "onlyletters" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(userService, never()).changePassword(any(), any());
    }

    // ===== ★ 회원 탈퇴 =====

    @Test
    @DisplayName("탈퇴 성공 시 200을 돌려주고 refresh 쿠키를 지운다")
    void withdraw_success() throws Exception {
        mockMvc.perform(delete("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(cookie().maxAge("refreshToken", 0));   // 수명 0 쿠키 = 삭제

        verify(userService).withdraw(1L);   // 1번 회원으로 탈퇴가 호출됐는지
    }

    @Test
    @DisplayName("체크아웃 전 예약이 있으면 409 USER_HAS_ACTIVE_RESERVATION을 돌려준다")
    void withdraw_hasActiveReservation() throws Exception {
        willThrow(new BusinessException(ErrorCode.USER_HAS_ACTIVE_RESERVATION))
                .given(userService).withdraw(1L);

        mockMvc.perform(delete("/api/users/me"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("USER_HAS_ACTIVE_RESERVATION"));
    }
}