package com.kdt.reservation.chat;

import com.kdt.reservation.chat.dto.OpenChatRoomRequest;
import com.kdt.reservation.chat.dto.OpenChatRoomResponse;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
@AutoConfigureMockMvc(addFilters = false)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    @BeforeEach
    void loginAsGuest() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(5L, null, List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("문의하기: 새로 만들었으면 201")
    void open_created() throws Exception {
        given(chatService.open(eq(5L), any(OpenChatRoomRequest.class))).willReturn(new OpenChatRoomResponse(10L, true));

        mockMvc.perform(post("/api/chat-rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "accommodationId": 185 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roomId").value(10))
                .andExpect(jsonPath("$.data.created").value(true));
    }

    @Test
    @DisplayName("문의하기: 이미 있던 방이면 200")
    void open_existing() throws Exception {
        given(chatService.open(eq(5L), any(OpenChatRoomRequest.class))).willReturn(new OpenChatRoomResponse(10L, false));

        mockMvc.perform(post("/api/chat-rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "accommodationId": 185 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(false));
    }

    @Test
    @DisplayName("보내기: 공백만 보내면 400 이고 서비스를 부르지 않는다")
    void send_blank() throws Exception {
        mockMvc.perform(post("/api/chat-rooms/10/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "content": "    " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(chatService, never()).send(any(), any(), any());
    }

    @Test
    @DisplayName("보내기: 500자를 넘으면 400")
    void send_tooLong() throws Exception {
        String content = "가".repeat(501);

        mockMvc.perform(post("/api/chat-rooms/10/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"content\": \"" + content + "\" }"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("메시지 목록: 쿼리 파라미터를 그대로 서비스에 넘긴다")
    void getMessages_params() throws Exception {
        mockMvc.perform(get("/api/chat-rooms/10/messages").param("before", "120").param("size", "2"))
                .andExpect(status().isOk());

        verify(chatService).getMessages(5L, 10L, 120L, null, 2);
    }

    @Test
    @DisplayName("읽음: lastReadMessageId 가 없으면 400")
    void read_missingId() throws Exception {
        mockMvc.perform(post("/api/chat-rooms/10/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verify(chatService, never()).read(any(), any(), any());
    }
}