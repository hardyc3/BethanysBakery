package com.bethanysbakery.admin.core.session;

import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import java.io.IOException;

/**
 * Single-flight admin session refresh.
 * Concurrent callers share one refresh call; a caller that arrives while a refresh is in flight
 * waits and reuses that refresh's result. A caller that arrives when idle performs a fresh refresh.
 */
public final class SessionRefresher {
    @FunctionalInterface
    public interface RefreshCall {
        AdminSession call() throws Exception;
    }

    private static final Object REFRESH_IN_FLIGHT = new Object();

    private final RefreshCall refreshCall;
    private final TokenStore tokenStore;
    private final Object lock = new Object();

    private volatile Object inFlight;          // REFRESH_IN_FLIGHT while a refresh runs
    private volatile AdminSession lastSession; // result of the most recent refresh
    private volatile Throwable lastError;      // failure of the most recent refresh

    public SessionRefresher(RefreshCall refreshCall, TokenStore tokenStore) {
        this.refreshCall = refreshCall;
        this.tokenStore = tokenStore;
    }

    /** Current access token from encrypted storage, or null if none. */
    public String accessToken() {
        AdminTokens tokens = tokenStore.load();
        return tokens == null ? null : tokens.accessToken;
    }

    /**
     * Rotate the refresh token. Single-flight: only the first caller performs the HTTP refresh;
     * concurrent callers block and reuse the result. Throws if refresh fails or no refresh token.
     */
    public AdminSession refresh() throws Exception {
        boolean performRefresh;
        synchronized (lock) {
            if (inFlight != null) {
                try {
                    while (inFlight != null) {
                        lock.wait();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Refresh interrupted", e);
                }
                // A refresh just completed: read its result under the lock.
                if (lastError != null) throw new IOException(lastError);
                return lastSession;
            }
            lastSession = null;
            lastError = null;
            inFlight = REFRESH_IN_FLIGHT;
            performRefresh = true;
        }
        // Outside the lock: perform the refresh if we are the caller.
        if (performRefresh) {
            try {
                AdminSession session = refreshCall.call();
                synchronized (lock) {
                    lastSession = session;
                    lastError = null;
                    inFlight = null;
                    lock.notifyAll();
                }
                tokenStore.save(new AdminTokens(session.accessToken, session.refreshToken));
                return session;
            } catch (Throwable t) {
                synchronized (lock) {
                    lastError = t;
                    lastSession = null;
                    inFlight = null;
                    lock.notifyAll();
                }
                throw new IOException(t);
            }
        }
        throw new IllegalStateException("Unexpected refresh state");
    }
}
