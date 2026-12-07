package com.bethanysbakery.admin.feature.catalog;

import java.util.Locale;

public final class ImageUploadValidator {
    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;

    private ImageUploadValidator() {}

    public static boolean isSupportedMimeType(String mimeType) {
        if (mimeType == null) return false;
        String normalized = mimeType.toLowerCase(Locale.ROOT);
        return "image/jpeg".equals(normalized)
                || "image/png".equals(normalized)
                || "image/webp".equals(normalized);
    }

    public static boolean isAcceptableSize(long sizeBytes) {
        return sizeBytes >= 0 && sizeBytes <= MAX_SIZE_BYTES;
    }
}
