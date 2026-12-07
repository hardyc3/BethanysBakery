package com.bethanysbakery.admin.feature.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ImageUploadValidatorTest {
    @Test
    void rejectsGifSvgAndOversizeFiles() {
        assertFalse(ImageUploadValidator.isSupportedMimeType("image/gif"));
        assertFalse(ImageUploadValidator.isSupportedMimeType("image/svg+xml"));
        assertFalse(ImageUploadValidator.isAcceptableSize(10L * 1024 * 1024 + 1));
    }

    @Test
    void acceptsPngJpegAndAtLimit() {
        assertTrue(ImageUploadValidator.isSupportedMimeType("image/png"));
        assertTrue(ImageUploadValidator.isSupportedMimeType("image/jpeg"));
        assertTrue(ImageUploadValidator.isAcceptableSize(10L * 1024 * 1024));
    }
}
