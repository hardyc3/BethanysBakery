package com.bethanysbakery.admin.core.storage;

public final class AdminTokens {
    public final String accessToken;
    public final String refreshToken;

    public AdminTokens(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }
}
