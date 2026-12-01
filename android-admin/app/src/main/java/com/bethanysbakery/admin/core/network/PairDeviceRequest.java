package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

public final class PairDeviceRequest {
    @SerializedName("pairingCode")
    public final String pairingCode;
    @SerializedName("deviceName")
    public final String deviceName;
    @SerializedName("publicKeyPem")
    public final String publicKeyPem;
    @SerializedName("csrPem")
    public final String csrPem;
    @SerializedName("appVersion")
    public final String appVersion;

    public PairDeviceRequest(String pairingCode, String deviceName, String publicKeyPem,
                             String csrPem, String appVersion) {
        this.pairingCode = pairingCode;
        this.deviceName = deviceName;
        this.publicKeyPem = publicKeyPem;
        this.csrPem = csrPem;
        this.appVersion = appVersion;
    }
}
