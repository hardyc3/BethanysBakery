package com.bethanysbakery.admin.core.network;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.List;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLPeerUnverifiedException;

public final class ApiError {
    private static final String PINNING_FAILURE = "Certificate pinning failure";

    private final String code;
    private final Integer status;
    private final String title;
    private final String detail;
    private final List<FieldError> fieldErrors;
    private final String requestId;
    private final Long retryAfterSeconds;

    public ApiError(String code, Integer status, String title, String detail,
                    List<FieldError> fieldErrors, String requestId, Long retryAfterSeconds) {
        this.code = code;
        this.status = status;
        this.title = title;
        this.detail = detail;
        this.fieldErrors = fieldErrors == null ? Collections.emptyList() : fieldErrors;
        this.requestId = requestId;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ApiError(String code, Integer status, String title) {
        this(code, status, title, null, null, null, null);
    }

    public ApiError(String code, Integer status, String title, String detail) {
        this(code, status, title, detail, null, null, null);
    }

    public String getCode() { return code; }
    public Integer getStatus() { return status; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }
    public List<FieldError> getFieldErrors() { return fieldErrors; }
    public String getRequestId() { return requestId; }
    public Long getRetryAfterSeconds() { return retryAfterSeconds; }

    public static ApiError fromHttp(int status, ProblemDetails problem, String requestId, String retryAfter) {
        Long retry = parseLong(retryAfter);
        String code = problem != null && problem.code != null ? problem.code : defaultCode(status);
        String title = problem != null && problem.title != null ? problem.title : "Request failed (" + status + ")";
        String detail = problem == null ? null : problem.detail;
        List<FieldError> errors = problem != null && problem.errors != null
                ? problem.errors : Collections.emptyList();
        String id = problem != null && problem.requestId != null ? problem.requestId : requestId;
        return new ApiError(code, status, title, detail, errors, id, retry);
    }

    public static ApiError fromThrowable(Throwable throwable) {
        if (throwable instanceof java.util.concurrent.CancellationException) {
            return new ApiError("CANCELLED", null, "Request cancelled");
        }
        if (isPinningFailure(throwable)) {
            return new ApiError("TLS_PINNING_FAILED", null, "Secure connection failed",
                    "The server certificate did not match the pinned keys. Check your network before retrying.");
        }
        if (throwable instanceof SSLPeerUnverifiedException || throwable instanceof SSLException) {
            return new ApiError("TLS_ERROR", null, "Secure connection failed",
                    "The device could not verify the server identity. Do not continue on an untrusted network.");
        }
        if (throwable instanceof SocketTimeoutException) {
            return new ApiError("TIMEOUT", null, "Request timed out",
                    "The server took too long to respond. Check your connection and retry.");
        }
        if (throwable instanceof IOException) {
            return new ApiError("NETWORK_UNAVAILABLE", null, "Network unavailable",
                    "No connection to the bakery server. Check the network and retry.");
        }
        return new ApiError("UNEXPECTED_ERROR", null, "Something went wrong", throwable.getMessage());
    }

    private static boolean isPinningFailure(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains(PINNING_FAILURE.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static Long parseLong(String value) {
        if (value == null) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String defaultCode(int status) {
        if (status == 400) return "VALIDATION_ERROR";
        if (status == 401) return "UNAUTHORIZED";
        if (status == 403) return "FORBIDDEN";
        if (status == 404) return "NOT_FOUND";
        if (status == 409) return "INVALID_STATE";
        if (status == 423) return "ACCOUNT_LOCKED";
        if (status == 429) return "RATE_LIMITED";
        if (status >= 500 && status <= 599) return "INTERNAL_ERROR";
        return "HTTP_ERROR";
    }
}
