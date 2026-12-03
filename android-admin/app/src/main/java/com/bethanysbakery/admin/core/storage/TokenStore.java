package com.bethanysbakery.admin.core.storage;

/** Encrypted at-rest storage for admin access/refresh tokens. */
public interface TokenStore {
    void save(AdminTokens tokens);

    AdminTokens load();

    void clear();

    /** Current access token, or null if no session. */
    default String accessToken() {
        AdminTokens tokens = load();
        return tokens == null ? null : tokens.accessToken;
    }
}
