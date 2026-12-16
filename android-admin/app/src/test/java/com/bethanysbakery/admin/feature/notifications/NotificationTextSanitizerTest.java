package com.bethanysbakery.admin.feature.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Provider error text must never carry raw email addresses, phone numbers, or tokens. */
class NotificationTextSanitizerTest {

    @Test
    void redactsEmailAddresses() {
        String cleaned = NotificationTextSanitizer.sanitize(
                "Provider rejected jane.doe+bakery@example.com: mailbox full");
        assertEquals("Provider rejected [redacted email]: mailbox full", cleaned);
    }

    @Test
    void redactsPhoneNumbers() {
        String cleaned = NotificationTextSanitizer.sanitize("SMS failed for +1 (303) 555-0199");
        assertTrue(cleaned.contains("[redacted phone]"));
        assertTrue(!cleaned.contains("0199"));
    }

    @Test
    void redactsBearerTokens() {
        String cleaned = NotificationTextSanitizer.sanitize("401 Bearer abc.def.ghi==");
        assertEquals("401 Bearer [redacted]", cleaned);
    }

    @Test
    void collapsesNewlinesAndCapsLength() {
        StringBuilder longError = new StringBuilder("first line\nsecond line ");
        for (int i = 0; i < 300; i++) longError.append('x');

        String cleaned = NotificationTextSanitizer.sanitize(longError.toString());

        assertTrue(cleaned.length() <= 240);
        assertTrue(cleaned.endsWith("\u2026"));
        assertTrue(!cleaned.contains("\n"));
    }

    @Test
    void blankErrorsBecomeNull() {
        assertNull(NotificationTextSanitizer.sanitize("   "));
        assertNull(NotificationTextSanitizer.sanitize(null));
    }

    @Test
    void channelSummaryFallsBackToMaskedPlaceholder() {
        assertEquals("EMAIL *** \u00b7 FAILED",
                NotificationTextSanitizer.channelSummary("email", null, "FAILED"));
        assertEquals("SMS ***1234", NotificationTextSanitizer.channelSummary("sms", "***1234", null));
    }

    @Test
    void channelSummaryRedactsUnexpectedRawDestination() {
        assertEquals("EMAIL [redacted email]",
                NotificationTextSanitizer.channelSummary("email", "jane@example.com", null));
    }
}
