package com.bethanysbakery.api.common;

/** Shared string helpers. */
public final class Strings {

    private Strings() {}

    /**
     * Returns {@code null} for null or blank input, otherwise the trimmed value. Useful for
     * normalizing optional request fields before persistence.
     */
    public static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
