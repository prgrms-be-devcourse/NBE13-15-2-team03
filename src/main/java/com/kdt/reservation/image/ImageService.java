package com.kdt.reservation.image;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.image.dto.UploadImageResponse;
import com.kdt.reservation.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ImageService {
    // images/2026/12/<UUID>.jpg
    private static final String OBJECT_NAME_FORMAT = "images/%d/%02d/%s.%s";

    private final UserService userService;
    private final GcsImageUploader gcsImageUploader;

    public UploadImageResponse upload(Long userId, MultipartFile file) {
        this.userService.findActiveUser(userId);
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        LocalDate today = LocalDate.now();
        byte[] bytes = this.readBytes(file);
        ImageType type = ImageType.detect(bytes)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_FILE_TYPE));

        String objectName = OBJECT_NAME_FORMAT.formatted(
                today.getYear(), today.getMonthValue(), UUID.randomUUID(), type.getExtension());

        String uploadedUrl = this.gcsImageUploader.upload(objectName, type.getContentType(), bytes);
        return new UploadImageResponse(uploadedUrl);
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.IMAGE_UPLOAD_FAILED);
        }
    }
}
