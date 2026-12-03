package com.bethanysbakery.admin.core.error;

import com.bethanysbakery.admin.core.network.ApiError;

public final class ApiErrorPresenter {
    private ApiErrorPresenter() { }

    public static String message(ApiError error) {
        if (error == null) return "Pairing failed. Retry or enter the code manually.";
        switch (error.getCode()) {
            case "UNAUTHORIZED":
                return "That pairing code is invalid or expired. Ask for a new QR code.";
            case "RATE_LIMITED":
                Long retry = error.getRetryAfterSeconds();
                return retry != null
                        ? "Too many attempts. Try again in " + retry + " seconds."
                        : "Too many attempts. Wait a moment and try again.";
            case "INVALID_STATE":
                return "Another device is already paired. Revoke it first.";
            case "TLS_PINNING_FAILED":
                return "The server certificate is not trusted. Check the network and retry.";
            case "TLS_ERROR":
                return "Could not verify the server identity. Do not continue on an untrusted network.";
            case "TIMEOUT":
                return "The server took too long to respond. Retry.";
            case "NETWORK_UNAVAILABLE":
                return "No network connection. Check connectivity and retry.";
            case "EMPTY_RESPONSE":
                return "The server returned an empty response. Retry.";
            case "INVALID_CREDENTIALS":
                return "Invalid email, password, or code. Try again.";
            case "ACCOUNT_LOCKED":
                Long locked = error.getRetryAfterSeconds();
                return locked != null
                        ? "Account locked. Try again in " + locked + " seconds."
                        : "Account locked. Try again later.";
            case "DEVICE_REVOKED":
            case "DEVICE_UNPAIRED":
                return "This device is no longer paired. Re-pair required.";
            default:
                // Raw server detail / throwable messages may contain internal host or stack information.
                return "Pairing failed. Retry or enter the code manually.";
        }
    }
}
