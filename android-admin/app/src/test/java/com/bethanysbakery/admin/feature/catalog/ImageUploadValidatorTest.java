package com.bethanysbakery.admin.feature.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ImageUploadValidatorTest {
    @Test
    void rejectsGifSvgAndOversizeFiles() {
        assertFalse(ImageUploadValidator.isSupportedMimeType("image/gif"));
        assertFalse(ImageUploadValidator.isSupportedMimeType("image/svg+xml"));
        assertFalse(ImageUploadValidator.isSupportedMimeType("application/octet-stream"));
        assertFalse(ImageUploadValidator.isSupportedMimeType(null));
        assertFalse(ImageUploadValidator.isAcceptableSize(10L * 1024 * 1024 + 1));
        assertFalse(ImageUploadValidator.isAcceptableSize(-1));
    }

    @Test
    void acceptsSupportedMimeTypesAndFileSizeBoundaries() {
        assertTrue(ImageUploadValidator.isSupportedMimeType("image/png"));
        assertTrue(ImageUploadValidator.isSupportedMimeType("image/jpeg"));
        assertTrue(ImageUploadValidator.isSupportedMimeType("image/webp"));
        assertTrue(ImageUploadValidator.isSupportedMimeType("IMAGE/WEBP"));
        assertTrue(ImageUploadValidator.isAcceptableSize(0));
        assertTrue(ImageUploadValidator.isAcceptableSize(10L * 1024 * 1024 - 1));
        assertTrue(ImageUploadValidator.isAcceptableSize(10L * 1024 * 1024));
    }
}
