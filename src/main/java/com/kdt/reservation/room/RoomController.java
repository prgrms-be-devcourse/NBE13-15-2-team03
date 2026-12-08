package com.kdt.reservation.room;

import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.room.dto.CreateRoomRequest;
import com.kdt.reservation.room.dto.CreateRoomResponse;
import com.kdt.reservation.room.dto.UpdateRoomRequest;
import com.kdt.reservation.room.dto.UpdateRoomResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// 객실 관리 API (명세 8절). 권한은 HOST 이고 SecurityConfig 에서 확인한다.
// 등록은 /api/accommodations, 수정·삭제는 /api/rooms 로 시작해서 메서드마다 전체 주소를 적었다.
@RestController
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    // 8.1 객실 등록. 경로의 id 는 객실을 추가할 숙소의 id 다.
    @PostMapping("/api/accommodations/{id}/rooms")
    public ApiResponse<CreateRoomResponse> create(@AuthenticationPrincipal Long userId,
                                                  @PathVariable Long id,
                                                  @Valid @RequestBody CreateRoomRequest request) {
        return ApiResponse.created(roomService.create(userId, id, request));
    }

    // 8.2 객실 수정·판매 중지
    @PatchMapping("/api/rooms/{roomId}")
    public ApiResponse<UpdateRoomResponse> update(@AuthenticationPrincipal Long userId,
                                                  @PathVariable Long roomId,
                                                  @Valid @RequestBody UpdateRoomRequest request) {
        return ApiResponse.success(roomService.update(userId, roomId, request));
    }

    // 8.3 객실 삭제
    @DeleteMapping("/api/rooms/{roomId}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long roomId) {
        roomService.delete(userId, roomId);
        return ApiResponse.success();
    }
}
