package com.kdt.reservation.config;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

@Configuration
public class GcsConfig {
    @Bean
    public Storage storage(@Value("${kdt.gcs.bucket}") String bucket,
                           @Value("${kdt.gcs.credentials-path}") String credentialsPath) throws IOException {
        
        if (bucket.isBlank()) {
            throw new IllegalStateException(".env의 GCS_BUCKET를 확인해 주세요.");
        }

        try (InputStream keyFile = new FileInputStream(credentialsPath)) {
            ServiceAccountCredentials credentials = ServiceAccountCredentials.fromStream(keyFile);

            return StorageOptions.newBuilder()
                    .setCredentials(credentials)
                    .build()
                    .getService();
        }
    }
}
