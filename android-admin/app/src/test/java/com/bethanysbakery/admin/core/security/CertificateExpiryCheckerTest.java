package com.bethanysbakery.admin.core.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

class CertificateExpiryCheckerTest {

    private final Instant now = Instant.parse("2026-11-25T12:00:00Z");

    @Test
    void validCertificateHasMoreThanFourteenDaysRemaining() {
        Instant expiry = now.plus(15, ChronoUnit.DAYS);

        assertEquals(CertificateStatus.VALID, CertificateExpiryChecker.status(expiry, now));
    }

    @Test
    void certificateExpiringInFourteenDaysWarns() {
        Instant expiry = now.plus(14, ChronoUnit.DAYS);

        assertEquals(CertificateStatus.EXPIRING_SOON, CertificateExpiryChecker.status(expiry, now));
    }

    @Test
    void expiredCertificateForcesRePairing() {
        assertEquals(CertificateStatus.EXPIRED, CertificateExpiryChecker.status(now.minusSeconds(1), now));
        assertEquals(CertificateStatus.EXPIRED, CertificateExpiryChecker.status(now, now));
    }
}
