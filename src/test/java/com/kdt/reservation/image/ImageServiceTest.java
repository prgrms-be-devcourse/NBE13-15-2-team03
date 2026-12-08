package com.kdt.reservation.image;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.image.dto.UploadImageResponse;
import com.kdt.reservation.user.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private static final String UPLOADED_URL = "https://storage.googleapis.com/test-bucket/images/2026/12/a.jpg";

    @Mock
    private UserService userService;

    @Mock
    private GcsImageUploader gcsImageUploader;

    @InjectMocks
    private ImageService imageService;

    private static MockMultipartFile file(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private String capturedObjectName() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(gcsImageUploader).upload(captor.capture(), any(), any());
        return captor.getValue();
    }

    @Test
    @DisplayName("업로드에 성공하면 업로더가 준 URL을 돌려준다")
    void upload_success() {
        given(gcsImageUploader.upload(any(), any(), any())).willReturn(UPLOADED_URL);

        UploadImageResponse response = imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG));

        assertThat(response.imageUrl()).isEqualTo(UPLOADED_URL);
        verify(userService).findActiveUser(1L);
    }

    @Test
    @DisplayName("객체 이름은 images/연/월 2자리/UUID.확장자 형식이다")
    void upload_objectName() {
        LocalDate before = LocalDate.now();
        imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG));
        LocalDate after = LocalDate.now();

        String objectName = capturedObjectName();
        assertThat(objectName).matches("images/\\d{4}/\\d{2}/" + UUID_PATTERN + "\\.jpg");
        assertThat(objectName.substring(0, "images/2026/12/".length())).isIn(prefix(before), prefix(after));
    }

    private static String prefix(LocalDate date) {
        return "images/%d/%02d/".formatted(date.getYear(), date.getMonthValue());
    }

    @Test
    @DisplayName("파일 내용 그대로 업로더에 넘긴다")
    void upload_passesBytes() {
        imageService.upload(1L, file("room.png", "image/png", ImageTestFiles.PNG));

        verify(gcsImageUploader).upload(any(), eq("image/png"), eq(ImageTestFiles.PNG));
    }

    @Test
    @DisplayName("WEBP는 webp 확장자와 image/webp로 올린다")
    void upload_webp() {
        imageService.upload(1L, file("room.webp", "image/webp", ImageTestFiles.WEBP));

        verify(gcsImageUploader).upload(any(), eq("image/webp"), any());
        assertThat(capturedObjectName()).endsWith(".webp");
    }

    @Test
    @DisplayName("확장자와 Content-Type을 속여도 파일 내용으로 판별한 값을 쓴다")
    void upload_ignoresClientFilenameAndContentType() {
        imageService.upload(1L, file("page.html", "text/html", ImageTestFiles.PNG));

        verify(gcsImageUploader).upload(any(), eq("image/png"), any());
        assertThat(capturedObjectName()).endsWith(".png").doesNotContain("page", "html");
    }

    @Test
    @DisplayName("원본 파일명의 경로 문자는 객체 이름에 들어가지 않는다")
    void upload_ignoresOriginalFilename() {
        imageService.upload(1L, file("../../etc/비밀 파일.jpg", "image/jpeg", ImageTestFiles.JPEG));

        assertThat(capturedObjectName()).matches("images/\\d{4}/\\d{2}/" + UUID_PATTERN + "\\.jpg");
    }

    @Test
    @DisplayName("같은 파일을 두 번 올리면 객체 이름이 서로 다르다")
    void upload_uniqueNames() {
        imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG));
        imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG));

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(gcsImageUploader, org.mockito.Mockito.times(2)).upload(captor.capture(), any(), any());
        assertThat(captor.getAllValues()).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("탈퇴했거나 없는 회원이면 401이고 업로드하지 않는다")
    void upload_inactiveUser() {
        given(userService.findActiveUser(1L)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(gcsImageUploader);
    }

    @Test
    @DisplayName("0바이트 파일이면 400 INVALID_INPUT이고 업로드하지 않는다")
    void upload_emptyFile() {
        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", new byte[0])))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_INPUT);

        verifyNoInteractions(gcsImageUploader);
    }

    @Test
    @DisplayName("회원 확인을 빈 파일 검사보다 먼저 한다")
    void upload_checksUserBeforeFile() {
        given(userService.findActiveUser(1L)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", new byte[0])))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("확장자와 Content-Type이 이미지여도 내용이 이미지가 아니면 400 INVALID_FILE_TYPE이다")
    void upload_fakeImage() {
        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.TEXT)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FILE_TYPE);

        verify(gcsImageUploader, never()).upload(any(), any(), any());
    }

    @Test
    @DisplayName("허용하지 않는 이미지 형식(GIF)은 400 INVALID_FILE_TYPE이다")
    void upload_gif() {
        assertThatThrownBy(() -> imageService.upload(1L, file("room.gif", "image/gif", ImageTestFiles.GIF)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FILE_TYPE);

        verify(gcsImageUploader, never()).upload(any(), any(), any());
    }

    @Test
    @DisplayName("시그니처보다 짧은 파일은 400 INVALID_FILE_TYPE이다")
    void upload_tooShort() {
        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", new byte[]{(byte) 0xFF})))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FILE_TYPE);
    }

    @Test
    @DisplayName("파일을 읽다 실패하면 500 IMAGE_UPLOAD_FAILED이다")
    void upload_readFails() throws IOException {
        MultipartFile broken = mock(MultipartFile.class);
        given(broken.isEmpty()).willReturn(false);
        given(broken.getBytes()).willThrow(new IOException("disk error"));

        assertThatThrownBy(() -> imageService.upload(1L, broken))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.IMAGE_UPLOAD_FAILED);

        verifyNoInteractions(gcsImageUploader);
    }

    @Test
    @DisplayName("업로더가 실패하면 그 예외를 그대로 올린다")
    void upload_uploaderFails() {
        given(gcsImageUploader.upload(any(), any(), any()))
                .willThrow(new BusinessException(ErrorCode.IMAGE_UPLOAD_FAILED));

        assertThatThrownBy(() -> imageService.upload(1L, file("room.jpg", "image/jpeg", ImageTestFiles.JPEG)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.IMAGE_UPLOAD_FAILED);
    }
}
