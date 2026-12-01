package com.bethanysbakery.admin.core.storage;

import com.bethanysbakery.admin.core.security.EncryptedFileStore;

/** A2 writes tokens here; A1 only guarantees the encrypted-at-rest seam exists. */
public final class TokenStore {
    private static final String ACCESS_FILE = "access_token";
    private static final String REFRESH_FILE = "refresh_token";

    private final EncryptedFileStore secrets;

    public TokenStore(EncryptedFileStore secrets) {
        this.secrets = secrets;
    }

    public void save(AdminTokens tokens) {
        secrets.write(ACCESS_FILE, tokens.accessToken);
        secrets.write(REFRESH_FILE, tokens.refreshToken);
    }

    public AdminTokens load() {
        String access = secrets.read(ACCESS_FILE);
        if (access == null) return null;
        String refresh = secrets.read(REFRESH_FILE);
        if (refresh == null) return null;
        return new AdminTokens(access, refresh);
    }

    public void clear() {
        secrets.delete(ACCESS_FILE);
        secrets.delete(REFRESH_FILE);
    }
}
