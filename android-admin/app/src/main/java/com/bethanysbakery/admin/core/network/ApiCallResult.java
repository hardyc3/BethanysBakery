package com.bethanysbakery.admin.core.network;

public abstract class ApiCallResult<T> {
    private ApiCallResult() {}

    public static final class Success<T> extends ApiCallResult<T> {
        private final T value;

        public Success(T value) { this.value = value; }

        public T getValue() { return value; }
    }

    public static final class Failure<T> extends ApiCallResult<T> {
        private final ApiError error;

        public Failure(ApiError error) { this.error = error; }

        public ApiError getError() { return error; }
    }
}
