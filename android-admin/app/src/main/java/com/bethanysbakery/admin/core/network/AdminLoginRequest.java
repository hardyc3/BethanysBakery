package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

/** Request body of /admin/v1/auth/login. Password/TOTP/recovery are never logged or stored. */
public final class AdminLoginRequest {
    @SerializedName("email")
    public final String email;
    @SerializedName("password")
    public final String password;
    @SerializedName("totpCode")
    public final String totpCode;
    @SerializedName("recoveryCode")
    public final String recoveryCode;
    @SerializedName("appVersion")
    public final String appVersion;

    public AdminLoginRequest(String email, String password, String totpCode,
                             String recoveryCode, String appVersion) {
        this.email = email;
        this.password = password;
        this.totpCode = totpCode;
        this.recoveryCode = recoveryCode;
        this.appVersion = appVersion;
    }
}
