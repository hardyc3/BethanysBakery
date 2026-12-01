package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

public final class PairDeviceResponse {
    @SerializedName("deviceId")
    public final String deviceId;
    @SerializedName("apiKey")
    public final String apiKey;
    @SerializedName("clientCertificatePem")
    public final String clientCertificatePem;
    @SerializedName("caCertificatePem")
    public final String caCertificatePem;
    @SerializedName("certificateExpiresAt")
    public final String certificateExpiresAt;

    public PairDeviceResponse(String deviceId, String apiKey, String clientCertificatePem,
                              String caCertificatePem, String certificateExpiresAt) {
        this.deviceId = deviceId;
        this.apiKey = apiKey;
        this.clientCertificatePem = clientCertificatePem;
        this.caCertificatePem = caCertificatePem;
        this.certificateExpiresAt = certificateExpiresAt;
    }

    /** Gson cannot enforce Kotlin's former non-null contract, so validate every credential field. */
    public boolean isComplete() {
        return hasText(deviceId) && hasText(apiKey) && hasText(clientCertificatePem)
                && hasText(caCertificatePem) && hasText(certificateExpiresAt);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
