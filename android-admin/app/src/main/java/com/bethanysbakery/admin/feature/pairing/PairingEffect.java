package com.bethanysbakery.admin.feature.pairing;

public abstract class PairingEffect {
    private PairingEffect() { }

    public static final class Paired extends PairingEffect {
        private final String deviceId;
        private final long certificateExpiresAt;

        public Paired(String deviceId, long certificateExpiresAt) {
            this.deviceId = deviceId;
            this.certificateExpiresAt = certificateExpiresAt;
        }

        public String getDeviceId() { return deviceId; }
        public long getCertificateExpiresAt() { return certificateExpiresAt; }
    }
}
