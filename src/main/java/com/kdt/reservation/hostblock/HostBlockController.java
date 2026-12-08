package com.kdt.reservation.hostblock;

import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.hostblock.dto.HostBlockRequest;
import com.kdt.reservation.hostblock.dto.HostBlockResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 호스트 게스트 차단 API. /api/host/** 는 SecurityConfig 에서 HOST 전용
 */
@RestController
@RequestMapping("/api/host/blocks")
@RequiredArgsConstructor
public class HostBlockController {

    private final HostBlockService hostBlockService;

    @PostMapping
    public ApiResponse<HostBlockResponse> block(@AuthenticationPrincipal Long hostId,
                                                @Valid @RequestBody HostBlockRequest request) {
        return ApiResponse.created(hostBlockService.block(hostId, request));
    }

    @DeleteMapping("/{guestId}")
    public ApiResponse<Void> unblock(@AuthenticationPrincipal Long hostId,
                                     @PathVariable("guestId") Long guestId) {
        hostBlockService.unblock(hostId, guestId);
        return ApiResponse.success();
    }

    @GetMapping
    public ApiResponse<PageResponse<HostBlockResponse>> getMyBlocks(@AuthenticationPrincipal Long hostId,
                                                                    Pageable pageable) {
        return ApiResponse.page(hostBlockService.getMyBlocks(hostId, pageable));
    }
}