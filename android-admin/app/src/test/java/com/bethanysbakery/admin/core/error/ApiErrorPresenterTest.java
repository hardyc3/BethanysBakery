package com.bethanysbakery.admin.core.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.ApiError;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class ApiErrorPresenterTest {

    @Test
    void invalidCodeGivesActionablePairingMessage() {
        ApiError error = new ApiError("UNAUTHORIZED", 401, "Unauthorized", "Invalid pairing code");

        String message = ApiErrorPresenter.message(error);

        assertEquals("That pairing code is invalid or expired. Ask for a new QR code.", message);
    }

    @Test
    void rateLimitIncludesRetryDelayWhenServerSuppliesIt() {
        ApiError error = new ApiError("RATE_LIMITED", 429, "Too Many Requests", null, null, null, 60L);

        assertEquals("Too many attempts. Try again in 60 seconds.", ApiErrorPresenter.message(error));
    }

    @Test
    void pinningFailureWarnsAgainstUntrustedNetworks() {
        ApiError error = new ApiError("TLS_PINNING_FAILED", null, "Secure connection failed");

        String message = ApiErrorPresenter.message(error);

        assertTrue(message.contains("not trusted"));
    }

    @Test
    void unknownErrorNeverExposesRawServerDetail() {
        ApiError error = new ApiError("SERVER_ERROR", 500, "Server error", "jdbc://internal-db failed");

        assertEquals("Pairing failed. Retry or enter the code manually.", ApiErrorPresenter.message(error));
        assertTrue(!ApiErrorPresenter.message(error).contains("internal-db"));
    }

    @Test
    void localTransportAndStateErrorsHaveActionableCopy() {
        String invalidState = ApiErrorPresenter.message(
                new ApiError("INVALID_STATE", null, "Invalid state", "raw"));
        String tls = ApiErrorPresenter.message(
                new ApiError("TLS_ERROR", null, "TLS error", "raw"));
        String timeout = ApiErrorPresenter.message(
                new ApiError("TIMEOUT", null, "Timeout", "raw"));
        String offline = ApiErrorPresenter.message(
                new ApiError("NETWORK_UNAVAILABLE", null, "Offline", "raw"));
        String empty = ApiErrorPresenter.message(
                new ApiError("EMPTY_RESPONSE", null, "Empty", "raw"));
        String noRetryAfter = ApiErrorPresenter.message(
                new ApiError("RATE_LIMITED", 429, "Rate limited"));

        assertTrue(invalidState.contains("already paired"));
        assertTrue(tls.contains("untrusted network"));
        assertTrue(timeout.contains("too long"));
        assertTrue(offline.contains("No network"));
        assertTrue(empty.contains("empty response"));
        assertTrue(noRetryAfter.contains("Wait a moment"));
        for (String message : Arrays.asList(invalidState, tls, timeout, offline, empty, noRetryAfter)) {
            assertTrue(!message.contains("raw"));
        }
    }

    @Test
    void invalidCredentialsShowsGenericMessageWithoutRevealingAccount() {
        String message = ApiErrorPresenter.message(
                new ApiError("INVALID_CREDENTIALS", 401, "Unauthorized", "raw internal detail"));
        assertEquals("Invalid email, password, or code. Try again.", message);
        assertTrue(!message.contains("raw internal detail"));
    }

    @Test
    void lockedAccountShowsRemainingTime() {
        ApiError error = new ApiError("ACCOUNT_LOCKED", 423, "Account locked", null, null, null, 120L);
        assertEquals("Account locked. Try again in 120 seconds.", ApiErrorPresenter.message(error));
    }

    @Test
    void lockedAccountWithoutRetryAfterStillGeneric() {
        String message = ApiErrorPresenter.message(
                new ApiError("ACCOUNT_LOCKED", 423, "Account locked", "raw"));
        assertEquals("Account locked. Try again later.", message);
        assertTrue(!message.contains("raw"));
    }

    @Test
    void revokedOrUnpairedDeviceTellsUserToRepair() {
        assertTrue(ApiErrorPresenter.message(
                new ApiError("DEVICE_REVOKED", 401, "Unauthorized")).contains("no longer paired"));
        assertTrue(ApiErrorPresenter.message(
                new ApiError("DEVICE_UNPAIRED", 401, "Unauthorized")).contains("no longer paired"));
    }
}
