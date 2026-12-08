package com.kdt.reservation.hostblock;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kdt.reservation.hostblock.dto.HostBlockRequest;
import com.kdt.reservation.hostblock.dto.HostBlockResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HostBlockController.class)
@AutoConfigureMockMvc(addFilters = false)
class HostBlockControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HostBlockService hostBlockService;

    @BeforeEach
    void loginAsHost() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(7L, null, List.of(new SimpleGrantedAuthority("ROLE_HOST"))));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("차단 성공 시 201 과 차단 정보를 돌려준다")
    void block_success() throws Exception {
        given(hostBlockService.block(eq(7L), any(HostBlockRequest.class)))
                .willReturn(new HostBlockResponse(1L, 36L, "게스트", "노쇼", LocalDateTime.of(2026, 12, 1, 15, 0)));

        mockMvc.perform(post("/api/host/blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "guestId": 36, "reason": "노쇼" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.guestId").value(36))
                .andExpect(jsonPath("$.data.guestNickname").value("게스트"));
    }

    @Test
    @DisplayName("guestId 가 없으면 400 이고 서비스를 부르지 않는다")
    void block_missingGuestId() throws Exception {
        mockMvc.perform(post("/api/host/blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(hostBlockService, never()).block(any(), any());
    }

    @Test
    @DisplayName("해제 성공 시 200")
    void unblock_success() throws Exception {
        mockMvc.perform(delete("/api/host/blocks/36"))
                .andExpect(status().isOk());

        verify(hostBlockService).unblock(7L, 36L);
    }
}