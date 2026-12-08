package com.kdt.reservation.chat;

import com.kdt.reservation.chat.dto.*;
import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 숙소 문의 채팅 API
 * 대화방 열기만 GUEST 전용 (SecurityConfig). 나머지는 로그인 + 서비스에서 참여자 확인
 */
@RestController
@RequestMapping("/api/chat-rooms")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    // 새로 만들면 201, 이미 있으면 200
    @PostMapping
    public ApiResponse<OpenChatRoomResponse> open(@AuthenticationPrincipal Long userId,
                                                  @Valid @RequestBody OpenChatRoomRequest request) {
        OpenChatRoomResponse response = chatService.open(userId, request);
        return response.created() ? ApiResponse.created(response) : ApiResponse.success(response);
    }

    // ("/me" 가 "/{roomId}" 보다 먼저 매칭된다. 스프링은 글자 그대로인 경로를 우선한다)
    @GetMapping("/me")
    public ApiResponse<PageResponse<ChatRoomSummaryResponse>> getMyRooms(@AuthenticationPrincipal Long userId,
                                                                         Pageable pageable) {
        return ApiResponse.page(chatService.getMyRooms(userId, pageable));
    }

    @GetMapping("/{roomId}")
    public ApiResponse<ChatRoomDetailResponse> getRoom(@AuthenticationPrincipal Long userId,
                                                       @PathVariable("roomId") Long roomId) {
        return ApiResponse.success(chatService.getRoom(userId, roomId));
    }

    @GetMapping("/{roomId}/messages")
    public ApiResponse<ChatMessageListResponse> getMessages(@AuthenticationPrincipal Long userId,
                                                            @PathVariable("roomId") Long roomId,
                                                            @RequestParam(value = "before", required = false) Long before,
                                                            @RequestParam(value = "after", required = false) Long after,
                                                            @RequestParam(value = "size", required = false) Integer size) {
        return ApiResponse.success(chatService.getMessages(userId, roomId, before, after, size));
    }

    @PostMapping("/{roomId}/messages")
    public ApiResponse<ChatMessageResponse> send(@AuthenticationPrincipal Long userId,
                                                 @PathVariable("roomId") Long roomId,
                                                 @Valid @RequestBody SendChatMessageRequest request) {
        return ApiResponse.created(chatService.send(userId, roomId, request));
    }

    @PostMapping("/{roomId}/read")
    public ApiResponse<Void> read(@AuthenticationPrincipal Long userId,
                                  @PathVariable("roomId") Long roomId,
                                  @Valid @RequestBody ReadChatRequest request) {
        chatService.read(userId, roomId, request);
        return ApiResponse.success();
    }
}