package com.bethanysbakery.admin.core.storage;

import android.content.Context;
import android.content.SharedPreferences;

import com.bethanysbakery.admin.core.security.EncryptedFileStore;

import java.time.Instant;

/** Non-secret pairing metadata lives in SharedPreferences; secrets stay in encrypted files. */
public final class PairedDeviceStore {
    private static final String PREFERENCES = "paired_device";
    private static final String DEVICE_ID = "device_id";
    private static final String API_URL = "api_url";
    private static final String CERT_EXPIRY = "cert_expires_at";
    private static final String PAIRED_AT = "paired_at";
    private static final String API_KEY_FILE = "api_key";

    private final SharedPreferences preferences;
    private final EncryptedFileStore secrets;

    public PairedDeviceStore(Context context, EncryptedFileStore secrets) {
        this.preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        this.secrets = secrets;
    }

    public void save(PairedDevice device) {
        secrets.write(API_KEY_FILE, device.getApiKey());
        preferences.edit()
                .putString(DEVICE_ID, device.getDeviceId())
                .putString(API_URL, device.getApiUrl())
                .putString(CERT_EXPIRY, device.getCertificateExpiresAt().toString())
                .putString(PAIRED_AT, device.getPairedAt().toString())
                .apply();
    }

    public PairedDevice load() {
        String deviceId = preferences.getString(DEVICE_ID, null);
        String apiUrl = preferences.getString(API_URL, null);
        String expiry = preferences.getString(CERT_EXPIRY, null);
        if (deviceId == null || apiUrl == null || expiry == null) return null;
        Instant certificateExpiresAt = parseInstant(expiry);
        if (certificateExpiresAt == null) return null;
        String apiKey = secrets.read(API_KEY_FILE);
        if (apiKey == null) return null;
        Instant pairedAt = parseInstant(preferences.getString(PAIRED_AT, null));
        return new PairedDevice(deviceId, apiUrl, apiKey, certificateExpiresAt,
                pairedAt == null ? Instant.EPOCH : pairedAt);
    }

    public void clear() {
        preferences.edit().clear().apply();
        secrets.deleteAll();
    }

    private static Instant parseInstant(String value) {
        if (value == null) return null;
        try {
            return Instant.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
