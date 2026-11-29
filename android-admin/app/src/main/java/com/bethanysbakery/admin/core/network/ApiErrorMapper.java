package com.bethanysbakery.admin.core.network;

public final class ApiErrorMapper {
    private ApiErrorMapper() { }

    public static ApiError fromHttp(int status, ProblemDetails problem, String requestId, String retryAfter) {
        return ApiError.fromHttp(status, problem, requestId, retryAfter);
    }

    public static ApiError fromThrowable(Throwable throwable) {
        return ApiError.fromThrowable(throwable);
    }
}
