package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

/** Request body of /admin/v1/auth/refresh. */
public final class RefreshRequest {
    @SerializedName("refreshToken")
    public final String refreshToken;

    public RefreshRequest(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
