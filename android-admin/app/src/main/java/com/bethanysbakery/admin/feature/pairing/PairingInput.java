package com.bethanysbakery.admin.feature.pairing;

import okhttp3.HttpUrl;

public final class PairingInput {
    private final HttpUrl pairUrl;
    private final HttpUrl apiUrl;
    private final String code;

    public PairingInput(HttpUrl pairUrl, HttpUrl apiUrl, String code) {
        this.pairUrl = pairUrl;
        this.apiUrl = apiUrl;
        this.code = code;
    }

    public HttpUrl getPairUrl() { return pairUrl; }
    public HttpUrl getApiUrl() { return apiUrl; }
    public String getCode() { return code; }
}
