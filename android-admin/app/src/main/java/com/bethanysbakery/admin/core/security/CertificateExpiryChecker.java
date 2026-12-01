package com.bethanysbakery.admin.core.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class CertificateExpiryChecker {
    public static final int WARNING_WINDOW_DAYS = 14;

    private CertificateExpiryChecker() { }

    public static CertificateStatus status(Instant expiresAt) {
        return status(expiresAt, Instant.now());
    }

    public static CertificateStatus status(Instant expiresAt, Instant now) {
        if (!expiresAt.isAfter(now)) return CertificateStatus.EXPIRED;
        if (!expiresAt.isAfter(now.plus(WARNING_WINDOW_DAYS, ChronoUnit.DAYS))) {
            return CertificateStatus.EXPIRING_SOON;
        }
        return CertificateStatus.VALID;
    }
}
