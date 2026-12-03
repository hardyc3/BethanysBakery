package com.bethanysbakery.admin.core.storage;

import com.bethanysbakery.admin.core.security.EncryptedFileStore;

/** AES-GCM encrypted file store for admin tokens (Android Keystore backed). */
public final class EncryptedTokenStore implements TokenStore {
    private static final String ACCESS_FILE = "access_token";
    private static final String REFRESH_FILE = "refresh_token";

    private final EncryptedFileStore secrets;

    public EncryptedTokenStore(EncryptedFileStore secrets) {
        this.secrets = secrets;
    }

    @Override
    public void save(AdminTokens tokens) {
        secrets.write(ACCESS_FILE, tokens.accessToken);
        secrets.write(REFRESH_FILE, tokens.refreshToken);
    }

    @Override
    public AdminTokens load() {
        String access = secrets.read(ACCESS_FILE);
        if (access == null) return null;
        String refresh = secrets.read(REFRESH_FILE);
        if (refresh == null) return null;
        return new AdminTokens(access, refresh);
    }

    @Override
    public void clear() {
        secrets.delete(ACCESS_FILE);
        secrets.delete(REFRESH_FILE);
    }
}
