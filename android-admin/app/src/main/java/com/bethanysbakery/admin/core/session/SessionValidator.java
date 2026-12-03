package com.bethanysbakery.admin.core.session;

import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.ApiCallResult;

import java.util.function.Supplier;

/**
 * Validates the admin session on resume.
 * Calls GET /admin/v1/me when the last check is older than the stale window (5 minutes).
 * On failure the session is cleared and signedOut emits.
 */
public final class SessionValidator {
    private static final long STALE_WINDOW_MS = 5 * 60 * 1000;

    private final AuthRepository session;
    private final Supplier<Long> clock;

    public SessionValidator(AuthRepository session, Supplier<Long> clock) {
        this.session = session;
        this.clock = clock;
    }

    /**
     * Returns true if the session is usable (fresh or /me succeeded). False if the session is
     * missing or invalid; the caller should route to login.
     */
    public boolean validateOnResume() {
        if (!session.hasSession()) return false;
        long now = clock.get();
        if (now - session.lastMeCheck() <= STALE_WINDOW_MS) return true;
        ApiCallResult<AdminProfile> me = session.me();
        if (me instanceof ApiCallResult.Success) {
            session.setLastMeCheck(now);
            return true;
        }
        // Invalid or expired session: clear and let the UI route to login.
        session.signOut();
        return false;
    }
}
