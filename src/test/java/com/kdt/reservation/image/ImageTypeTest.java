package com.kdt.reservation.image;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTypeTest {

    @Test
    @DisplayName("JPEG 시그니처로 시작하면 JPEG로 판별한다")
    void detect_jpeg() {
        assertThat(ImageType.detect(ImageTestFiles.JPEG)).contains(ImageType.JPEG);
    }

    @Test
    @DisplayName("PNG 시그니처로 시작하면 PNG로 판별한다")
    void detect_png() {
        assertThat(ImageType.detect(ImageTestFiles.PNG)).contains(ImageType.PNG);
    }

    @Test
    @DisplayName("RIFF로 시작하고 8번째부터 WEBP이면 WEBP로 판별한다")
    void detect_webp() {
        assertThat(ImageType.detect(ImageTestFiles.WEBP)).contains(ImageType.WEBP);
    }

    @Test
    @DisplayName("형식마다 확장자와 Content-Type이 정해져 있다")
    void extensionAndContentType() {
        assertThat(ImageType.JPEG.getExtension()).isEqualTo("jpg");
        assertThat(ImageType.JPEG.getContentType()).isEqualTo("image/jpeg");
        assertThat(ImageType.PNG.getExtension()).isEqualTo("png");
        assertThat(ImageType.PNG.getContentType()).isEqualTo("image/png");
        assertThat(ImageType.WEBP.getExtension()).isEqualTo("webp");
        assertThat(ImageType.WEBP.getContentType()).isEqualTo("image/webp");
    }

    @Test
    @DisplayName("RIFF로 시작해도 WEBP가 아니면 판별하지 못한다")
    void detect_riffButNotWebp() {
        assertThat(ImageType.detect(ImageTestFiles.WAV)).isEmpty();
    }

    @Test
    @DisplayName("허용하지 않는 형식은 판별하지 못한다")
    void detect_notAllowed() {
        assertThat(ImageType.detect(ImageTestFiles.GIF)).isEmpty();
        assertThat(ImageType.detect(ImageTestFiles.PDF)).isEmpty();
        assertThat(ImageType.detect(ImageTestFiles.TEXT)).isEmpty();
    }

    @Test
    @DisplayName("빈 배열은 예외 없이 판별하지 못한다")
    void detect_empty() {
        assertThat(ImageType.detect(new byte[0])).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    @DisplayName("JPEG 시그니처보다 짧으면 예외 없이 판별하지 못한다")
    void detect_truncatedJpeg(int length) {
        assertThat(ImageType.detect(Arrays.copyOf(ImageTestFiles.JPEG, length))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 4, 7})
    @DisplayName("PNG 시그니처보다 짧으면 예외 없이 판별하지 못한다")
    void detect_truncatedPng(int length) {
        assertThat(ImageType.detect(Arrays.copyOf(ImageTestFiles.PNG, length))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 8, 11})
    @DisplayName("WEBP 표시까지 닿지 않는 길이면 예외 없이 판별하지 못한다")
    void detect_truncatedWebp(int length) {
        assertThat(ImageType.detect(Arrays.copyOf(ImageTestFiles.WEBP, length))).isEmpty();
    }

    @Test
    @DisplayName("WEBP 표시까지만 있는 12바이트도 WEBP로 판별한다")
    void detect_webpExactLength() {
        assertThat(ImageType.detect(Arrays.copyOf(ImageTestFiles.WEBP, 12))).contains(ImageType.WEBP);
    }
}
