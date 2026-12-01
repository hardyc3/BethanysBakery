package com.bethanysbakery.admin.feature.login;

public final class PostPairingUiState {
    private final String deviceId;
    private final long certificateExpiresAt;

    public PostPairingUiState(String deviceId, long certificateExpiresAt) {
        this.deviceId = deviceId == null ? "" : deviceId;
        this.certificateExpiresAt = certificateExpiresAt;
    }

    public String getDeviceId() { return deviceId; }
    public long getCertificateExpiresAt() { return certificateExpiresAt; }
}
