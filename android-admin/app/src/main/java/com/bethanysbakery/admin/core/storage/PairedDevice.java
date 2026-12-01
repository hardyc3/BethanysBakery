package com.bethanysbakery.admin.core.storage;

import java.time.Instant;
import java.util.Objects;

public final class PairedDevice {
    private final String deviceId;
    private final String apiUrl;
    private final String apiKey;
    private final Instant certificateExpiresAt;
    private final Instant pairedAt;

    public PairedDevice(String deviceId, String apiUrl, String apiKey,
                        Instant certificateExpiresAt, Instant pairedAt) {
        this.deviceId = deviceId;
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.certificateExpiresAt = certificateExpiresAt;
        this.pairedAt = pairedAt;
    }

    public String getDeviceId() { return deviceId; }
    public String getApiUrl() { return apiUrl; }
    public String getApiKey() { return apiKey; }
    public Instant getCertificateExpiresAt() { return certificateExpiresAt; }
    public Instant getPairedAt() { return pairedAt; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof PairedDevice)) return false;
        PairedDevice that = (PairedDevice) other;
        return Objects.equals(deviceId, that.deviceId)
                && Objects.equals(apiUrl, that.apiUrl)
                && Objects.equals(apiKey, that.apiKey)
                && Objects.equals(certificateExpiresAt, that.certificateExpiresAt)
                && Objects.equals(pairedAt, that.pairedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(deviceId, apiUrl, apiKey, certificateExpiresAt, pairedAt);
    }
}
