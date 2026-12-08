package com.kdt.reservation.image;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.image.dto.UploadImageResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ImageController.class)
@AutoConfigureMockMvc(addFilters = false)
class ImageControllerTest {

    private static final String IMAGE_URL = "https://storage.googleapis.com/test-bucket/images/2026/12/8f3a1c.jpg";

    private static final UsernamePasswordAuthenticationToken LOGIN_USER_1 =
            new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ImageService imageService;

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_USER_1);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    private static MockMultipartFile jpegPart(String partName) {
        return new MockMultipartFile(partName, "room.jpg", "image/jpeg", ImageTestFiles.JPEG);
    }

    @Test
    @DisplayName("업로드 성공 시 201과 imageUrl을 돌려준다")
    void upload_success() throws Exception {
        given(imageService.upload(eq(1L), any(MultipartFile.class))).willReturn(new UploadImageResponse(IMAGE_URL));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.imageUrl").value(IMAGE_URL));
    }

    @Test
    @DisplayName("file 파트와 로그인한 회원 id를 서비스에 넘긴다")
    void upload_passesFileAndUserId() throws Exception {
        given(imageService.upload(any(), any())).willReturn(new UploadImageResponse(IMAGE_URL));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isCreated());

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(imageService).upload(eq(1L), captor.capture());
        assertThat(captor.getValue().getBytes()).isEqualTo(ImageTestFiles.JPEG);
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("room.jpg");
    }

    @Test
    @DisplayName("file 파트가 없으면 400 INVALID_INPUT이고 field는 file이다")
    void upload_missingPart() throws Exception {
        mockMvc.perform(multipart("/api/images"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("file"))
                .andExpect(jsonPath("$.errors[0].reason").value("필수 값입니다."));

        verify(imageService, never()).upload(any(), any());
    }

    @Test
    @DisplayName("파트 이름이 file이 아니면 400 INVALID_INPUT이다")
    void upload_wrongPartName() throws Exception {
        mockMvc.perform(multipart("/api/images").file(jpegPart("image")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("file"));

        verify(imageService, never()).upload(any(), any());
    }

    @Test
    @DisplayName("multipart가 아닌 요청이면 400 INVALID_INPUT이다")
    void upload_notMultipart() throws Exception {
        mockMvc.perform(post("/api/images").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(imageService, never()).upload(any(), any());
    }

    @Test
    @DisplayName("빈 파일이면 400 INVALID_INPUT이다")
    void upload_emptyFile() throws Exception {
        given(imageService.upload(any(), any())).willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("허용하지 않는 형식이면 400 INVALID_FILE_TYPE이다")
    void upload_invalidFileType() throws Exception {
        given(imageService.upload(any(), any())).willThrow(new BusinessException(ErrorCode.INVALID_FILE_TYPE));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_FILE_TYPE"))
                .andExpect(jsonPath("$.message").value("허용되지 않은 파일 형식입니다."));
    }

    @Test
    @DisplayName("탈퇴한 회원이면 401 UNAUTHORIZED이다")
    void upload_inactiveUser() throws Exception {
        given(imageService.upload(any(), any())).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("업로드에 실패하면 500 IMAGE_UPLOAD_FAILED이고 원인은 응답에 담지 않는다")
    void upload_failed() throws Exception {
        given(imageService.upload(any(), any())).willThrow(new BusinessException(ErrorCode.IMAGE_UPLOAD_FAILED));

        mockMvc.perform(multipart("/api/images").file(jpegPart("file")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("IMAGE_UPLOAD_FAILED"))
                .andExpect(jsonPath("$.message").value("이미지 업로드 중 오류가 발생했습니다."))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }
}
