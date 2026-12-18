package com.bethanysbakery.admin.feature.notifications;

import java.util.Locale;
import java.util.regex.Pattern;

/** Keeps provider errors readable without leaking customer contact details into the UI. */
public final class NotificationTextSanitizer {
    private static final int MAX_LENGTH = 240;
    private static final Pattern EMAIL = Pattern.compile(
            "(?i)[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{6,}\\d");
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/-]+=*");

    private NotificationTextSanitizer() {
    }

    public static String sanitize(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        String cleaned = EMAIL.matcher(value).replaceAll("[redacted email]");
        cleaned = PHONE.matcher(cleaned).replaceAll("[redacted phone]");
        cleaned = BEARER.matcher(cleaned).replaceAll("Bearer [redacted]");
        cleaned = cleaned.replaceAll("[\\r\\n]+", " ").trim();
        if (cleaned.length() > MAX_LENGTH) {
            cleaned = cleaned.substring(0, MAX_LENGTH - 1) + "\u2026";
        }
        return cleaned;
    }

    public static String channelSummary(String channel, String masked, String status) {
        String safeChannel = channel == null ? "CHANNEL" : channel.toUpperCase(Locale.US);
        String safeDestination = sanitize(masked);
        if (safeDestination == null) safeDestination = "***";
        String safeStatus = status == null ? "" : " \u00b7 " + status;
        return safeChannel + " " + safeDestination + safeStatus;
    }
}
