package com.kdt.reservation.image;

import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class GcsImageUploader {
    private static final String PUBLIC_URL_FORMAT = "https://storage.googleapis.com/%s/%s";

    private final Storage storage;
    private final String bucket;

    public GcsImageUploader(Storage storage, @Value("${kdt.gcs.bucket}") String bucket) {
        this.storage = storage;
        this.bucket = bucket;
    }

    public String upload(String objectName, String contentType, byte[] bytes) {
        try {
            BlobInfo blobInfo = BlobInfo.newBuilder(bucket, objectName)
                    .setContentType(contentType).build();
            storage.create(blobInfo, bytes);
        } catch (StorageException err) {
            log.error("이미지 업로드 실패: {}", objectName, err);
            throw new BusinessException(ErrorCode.IMAGE_UPLOAD_FAILED);
        }
        return PUBLIC_URL_FORMAT.formatted(bucket, objectName);
    }
}

