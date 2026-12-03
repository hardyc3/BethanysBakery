package com.bethanysbakery.admin.core.network;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

/**
 * OkHttp authenticator for admin 401s.
 * - Handles 401 once (a retried 401 is not refreshed again).
 * - Never refreshes the /auth/refresh request itself (avoids refresh loops).
 * - Single-flight refresh: concurrent 401s share one refresh call; waiters reuse the result.
 * - On refresh failure: clears tokens and invokes onRefreshFailed (caller routes to login).
 */
public final class RefreshAuthenticator implements Authenticator {
    private static final String REFRESH_PATH = "/auth/refresh";
    private static final Object REFRESH_IN_FLIGHT = new Object();

    private final RefreshExecutor refresh;
    private final java.util.function.Supplier<String> accessToken;
    private final Runnable onRefreshFailed;

    private final Object lock = new Object();
    private volatile Object inFlight;
    private volatile AdminSession lastSession;
    private volatile Throwable lastError;

    public RefreshAuthenticator(RefreshExecutor refresh,
                                java.util.function.Supplier<String> accessToken,
                                Runnable onRefreshFailed) {
        this.refresh = refresh;
        this.accessToken = accessToken;
        this.onRefreshFailed = onRefreshFailed;
    }

    @Override
    public Request authenticate(Route route, Response response) throws IOException {
        if (response.priorResponse() != null) {
            // Already retried once: do not refresh again.
            return null;
        }
        if (isRefreshRequest(response.request())) {
            // Refresh token invalid: do not self-refresh.
            return null;
        }
        AdminSession session = refreshOnce();
        if (session != null) {
            return response.request().newBuilder()
                    .header("Authorization", "Bearer " + accessToken.get())
                    .build();
        }
        onRefreshFailed.run();
        return null;
    }

    private AdminSession refreshOnce() throws IOException {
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
                performRefresh = false;
            } else {
                lastSession = null;
                lastError = null;
                inFlight = REFRESH_IN_FLIGHT;
                performRefresh = true;
            }
        }
        if (performRefresh) {
            try {
                AdminSession session = refresh.refresh();
                synchronized (lock) {
                    lastSession = session;
                    lastError = null;
                    inFlight = null;
                    lock.notifyAll();
                }
                return session;
            } catch (Throwable t) {
                synchronized (lock) {
                    lastError = t;
                    lastSession = null;
                    inFlight = null;
                    lock.notifyAll();
                }
                throw new IOException("Refresh failed", t);
            }
        }
        if (lastError != null) {
            throw new IOException("Refresh failed", lastError);
        }
        return lastSession;
    }

    /** Refresh callable. Throws when the refresh token is invalid or missing. */
    @FunctionalInterface
    public interface RefreshExecutor {
        AdminSession refresh() throws Exception;
    }

    private static boolean isRefreshRequest(Request request) {
        return request.url().encodedPath().contains(REFRESH_PATH);
    }
}
