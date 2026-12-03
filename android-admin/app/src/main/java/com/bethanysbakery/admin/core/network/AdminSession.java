package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

/** Response of /admin/v1/auth/login and /admin/v1/auth/refresh. */
public final class AdminSession {
    @SerializedName("accessToken")
    public final String accessToken;
    @SerializedName("refreshToken")
    public final String refreshToken;
    @SerializedName("expiresIn")
    public final int expiresIn;
    @SerializedName("admin")
    public final AdminProfile admin;

    public AdminSession(String accessToken, String refreshToken, int expiresIn, AdminProfile admin) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresIn = expiresIn;
        this.admin = admin;
    }
}
