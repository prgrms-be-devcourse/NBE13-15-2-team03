package com.kdt.reservation.image;

import java.nio.charset.StandardCharsets;

final class ImageTestFiles {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46};
    static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
    static final byte[] WEBP = riff("WEBP");
    static final byte[] WAV = riff("WAVE");
    static final byte[] GIF = "GIF89a-not-allowed".getBytes(StandardCharsets.US_ASCII);
    static final byte[] PDF = "%PDF-1.7 not an image".getBytes(StandardCharsets.US_ASCII);
    static final byte[] TEXT = "plain text, not an image".getBytes(StandardCharsets.US_ASCII);

    private ImageTestFiles() {
    }

    private static byte[] riff(String format) {
        byte[] bytes = new byte[16];
        System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII), 0, bytes, 0, 4);
        bytes[4] = 0x08;
        System.arraycopy(format.getBytes(StandardCharsets.US_ASCII), 0, bytes, 8, 4);
        System.arraycopy("VP8 ".getBytes(StandardCharsets.US_ASCII), 0, bytes, 12, 4);
        return bytes;
    }
}
