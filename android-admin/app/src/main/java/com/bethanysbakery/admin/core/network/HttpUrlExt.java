package com.bethanysbakery.admin.core.network;

import okhttp3.HttpUrl;

public final class HttpUrlExt {
    private HttpUrlExt() {}

    /** Retrofit base URLs must end in '/'; configured admin API URLs intentionally do not. */
    public static HttpUrl asApiBaseUrl(HttpUrl url) {
        if (url.encodedPath().endsWith("/")) return url;
        return url.newBuilder().addPathSegment("").build();
    }
}
