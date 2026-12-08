package com.kdt.reservation.image;

import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.image.dto.UploadImageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {
    private final ImageService imageService;

    @PostMapping
    public ApiResponse<UploadImageResponse> upload(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal Long userId
    ) {
        return ApiResponse.created(this.imageService.upload(userId, file));
    }
}
