package com.kdt.reservation.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GcsConfigTest {

    private final GcsConfig gcsConfig = new GcsConfig();

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t"})
    @DisplayName("버킷 이름이 비어 있으면 키 파일을 열기 전에 실패한다")
    void storage_blankBucket(String bucket) {
        assertThatThrownBy(() -> gcsConfig.storage(bucket, "no-such-key.json"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GCS_BUCKET");
    }

    @Test
    @DisplayName("키 파일이 없으면 실패한다")
    void storage_missingKeyFile(@TempDir Path tempDir) {
        String missingPath = tempDir.resolve("no-such-key.json").toString();

        assertThatThrownBy(() -> gcsConfig.storage("test-bucket", missingPath))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    @DisplayName("키 파일이 서비스 계정 키가 아니면 실패한다")
    void storage_notServiceAccountKey(@TempDir Path tempDir) throws IOException {
        Path keyFile = Files.writeString(tempDir.resolve("not-a-key.json"), "{}");

        assertThatThrownBy(() -> gcsConfig.storage("test-bucket", keyFile.toString()))
                .isInstanceOf(IOException.class);
    }
}
