package com.kdt.reservation.image;

import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GcsImageUploaderTest {

    private static final String BUCKET = "test-bucket";
    private static final String OBJECT_NAME = "images/2026/12/8f3a1c.jpg";

    @Mock
    private Storage storage;

    private GcsImageUploader uploader;

    @BeforeEach
    void setUp() {
        uploader = new GcsImageUploader(storage, BUCKET);
    }

    @Test
    @DisplayName("버킷, 객체 이름, Content-Type, 파일 내용을 GCS에 넘긴다")
    void upload_passesBlobInfo() {
        uploader.upload(OBJECT_NAME, "image/jpeg", ImageTestFiles.JPEG);

        ArgumentCaptor<BlobInfo> captor = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).create(captor.capture(), eq(ImageTestFiles.JPEG));
        BlobInfo blobInfo = captor.getValue();
        assertThat(blobInfo.getBucket()).isEqualTo(BUCKET);
        assertThat(blobInfo.getName()).isEqualTo(OBJECT_NAME);
        assertThat(blobInfo.getContentType()).isEqualTo("image/jpeg");
    }

    @Test
    @DisplayName("공개 URL을 버킷, 객체 이름 순서로 만들어 돌려준다")
    void upload_returnsPublicUrl() {
        String url = uploader.upload(OBJECT_NAME, "image/jpeg", ImageTestFiles.JPEG);

        assertThat(url).isEqualTo("https://storage.googleapis.com/test-bucket/images/2026/12/8f3a1c.jpg");
    }

    @Test
    @DisplayName("GCS 호출이 실패하면 500 IMAGE_UPLOAD_FAILED로 바꾼다")
    void upload_storageFails() {
        given(storage.create(any(BlobInfo.class), any(byte[].class)))
                .willThrow(new StorageException(403, "forbidden"));

        assertThatThrownBy(() -> uploader.upload(OBJECT_NAME, "image/jpeg", ImageTestFiles.JPEG))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.IMAGE_UPLOAD_FAILED);
    }

    @Test
    @DisplayName("GCS 예외가 아닌 오류는 감추지 않고 그대로 올린다")
    void upload_otherExceptionPropagates() {
        given(storage.create(any(BlobInfo.class), any(byte[].class)))
                .willThrow(new IllegalStateException("bug"));

        assertThatThrownBy(() -> uploader.upload(OBJECT_NAME, "image/jpeg", ImageTestFiles.JPEG))
                .isInstanceOf(IllegalStateException.class);
    }
}
