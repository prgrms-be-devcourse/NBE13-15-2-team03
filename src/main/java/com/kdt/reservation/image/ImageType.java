package com.kdt.reservation.image;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum ImageType {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp");

    // JPEG: FF D8 FF
    // PNG:  89 50 4E 47 0D 0A 1A 0A
    // WEBP: 0-3 RIFF / 8-11 WEBP
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] RIFF_SIGNATURE = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_SIGNATURE = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final int WEBP_SIGNATURE_OFFSET = 8;

    private final String extension;
    private final String contentType;


    public static Optional<ImageType> detect(byte[] bytes) {
        if (startsWith(bytes, 0, JPEG_SIGNATURE)) {
            return Optional.of(JPEG);
        }
        if (startsWith(bytes, 0, PNG_SIGNATURE)) {
            return Optional.of(PNG);
        }
        if (startsWith(bytes, 0, RIFF_SIGNATURE) &&
                startsWith(bytes, WEBP_SIGNATURE_OFFSET, WEBP_SIGNATURE)
        ) {
            return Optional.of(WEBP);
        }

        return Optional.empty();
    }

    // bytes의 offset 위치부터 signature와 같은지 본다
    private static boolean startsWith(byte[] bytes, int offset, byte[] signature) {
        if (bytes.length < signature.length + offset) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[offset + i] == signature[i]) {
                continue;
            }
            return false;
        }
        return true;
    }
}
