package com.bethanysbakery.admin.core.network;

import java.io.IOException;
import java.util.function.Supplier;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/** Attaches Authorization: Bearer <access token> to every outgoing request. Token read at request time. */
public final class BearerInterceptor implements Interceptor {
    private final Supplier<String> accessToken;

    public BearerInterceptor(Supplier<String> accessToken) {
        this.accessToken = accessToken;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String token = accessToken.get();
        if (token != null && !token.isEmpty()) {
            request = request.newBuilder()
                    .header("Authorization", "Bearer " + token)
                    .build();
        }
        return chain.proceed(request);
    }
}
