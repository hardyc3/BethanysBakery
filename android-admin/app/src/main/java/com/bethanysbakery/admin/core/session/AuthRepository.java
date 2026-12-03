package com.bethanysbakery.admin.core.session;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiErrorMapper;
import com.bethanysbakery.admin.core.network.AdminLoginRequest;
import com.bethanysbakery.admin.core.network.ProblemDetails;
import com.bethanysbakery.admin.core.network.RefreshRequest;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.List;

import javax.inject.Inject;

/**
 * Admin session: login, refresh (single-flight), logout, profile, devices, revoke.
 * Tokens are encrypted at rest (TokenStore). Password/TOTP/recovery are never stored.
 */
public final class AuthRepository {
    public static final String SESSION_EXPIRED = "SESSION_EXPIRED";

    private final AdminApi api;
    private final TokenStore tokenStore;
    private final Object refreshLock = new Object();

    private final MutableLiveData<Boolean> signedOut = new MutableLiveData<>(false);

    private volatile Long lastMeCheck = 0L;
    private volatile Object refreshInFlight;
    private volatile AdminSession refreshLastSession;
    private volatile Throwable refreshLastError;

    @Inject
    public AuthRepository(AdminApi api, TokenStore tokenStore) {
        this.api = api;
        this.tokenStore = tokenStore;
    }

    @NonNull
    public LiveData<Boolean> signedOut() {
        return signedOut;
    }

    /** Emits signed-out state without throwing when there is no main looper (JVM unit tests). */
    private void emitSignedOut(boolean value) {
        try {
            signedOut.postValue(value);
        } catch (Throwable ignored) {
            // No main looper available (plain JVM). The synchronous state changes have already been applied.
        }
    }

    public String accessToken() {
        AdminTokens tokens = tokenStore.load();
        return tokens == null ? null : tokens.accessToken;
    }

    public boolean hasSession() {
        return tokenStore.load() != null;
    }

    public void clearTokens() {
        tokenStore.clear();
        emitSignedOut(true);
    }

    public void signOut() {
        clearTokens();
    }

    public long lastMeCheck() {
        return lastMeCheck == null ? 0L : lastMeCheck;
    }

    public void setLastMeCheck(long millis) {
        this.lastMeCheck = millis;
    }

    public ApiCallResult<AdminSession> login(AdminLoginRequest request) {
        try {
            retrofit2.Response<AdminSession> response = api.loginAdmin(request).execute();
            if (response.isSuccessful() && response.body() != null) {
                AdminSession session = response.body();
                tokenStore.save(new AdminTokens(session.accessToken, session.refreshToken));
                emitSignedOut(false);
                return new ApiCallResult.Success<>(session);
            }
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromHttp(
                    response.code(), parseProblem(response.errorBody()), response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
        }
    }

    /**
     * Rotate the refresh token. Single-flight: concurrent callers share one HTTP refresh and reuse
     * the result. On failure, tokens are cleared and signedOut emits.
     */
    public ApiCallResult<AdminSession> refresh() {
        boolean performRefresh;
        synchronized (refreshLock) {
            if (refreshInFlight != null) {
                try {
                    while (refreshInFlight != null) {
                        refreshLock.wait();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
                }
                performRefresh = false;
            } else {
                refreshLastSession = null;
                refreshLastError = null;
                refreshInFlight = new Object();
                performRefresh = true;
            }
        }
        if (performRefresh) {
            try {
                AdminTokens tokens = tokenStore.load();
                if (tokens == null || tokens.refreshToken == null) {
                    throw new IOException("No refresh token");
                }
                retrofit2.Response<AdminSession> response =
                        api.refreshAdminSession(new RefreshRequest(tokens.refreshToken)).execute();
                AdminSession session;
                if (response.isSuccessful() && response.body() != null) {
                    session = response.body();
                } else {
                    throw new IOException("Refresh failed: " + response.code());
                }
                synchronized (refreshLock) {
                    refreshLastSession = session;
                    refreshLastError = null;
                    refreshInFlight = null;
                    refreshLock.notifyAll();
                }
                tokenStore.save(new AdminTokens(session.accessToken, session.refreshToken));
                return new ApiCallResult.Success<>(session);
            } catch (Exception e) {
                synchronized (refreshLock) {
                    refreshLastError = e;
                    refreshLastSession = null;
                    refreshInFlight = null;
                    refreshLock.notifyAll();
                }
                clearTokens();
                return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
            }
        }
        if (refreshLastError != null) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(refreshLastError));
        }
        return new ApiCallResult.Success<>(refreshLastSession);
    }

    public ApiCallResult<Void> logout() {
        try {
            api.logoutAdmin().execute();
        } catch (Exception ignored) {
            // Best-effort server revocation; always clear locally.
        }
        tokenStore.clear();
        emitSignedOut(true);
        return new ApiCallResult.Success<>(null);
    }

    public ApiCallResult<AdminProfile> me() {
        try {
            retrofit2.Response<AdminProfile> response = api.getAdminProfile().execute();
            if (response.isSuccessful() && response.body() != null) {
                lastMeCheck = System.currentTimeMillis();
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromHttp(
                    response.code(), parseProblem(response.errorBody()), response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
        }
    }

    public ApiCallResult<List<AdminDeviceSummary>> devices() {
        try {
            retrofit2.Response<List<AdminDeviceSummary>> response = api.listAdminDevices().execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromHttp(
                    response.code(), parseProblem(response.errorBody()), response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
        }
    }

    public ApiCallResult<Void> revoke(String deviceId) {
        try {
            retrofit2.Response<Void> response = api.revokeAdminDevice(deviceId).execute();
            if (response.isSuccessful() || response.code() == 204) {
                return new ApiCallResult.Success<>(null);
            }
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromHttp(
                    response.code(), parseProblem(response.errorBody()), response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(e));
        }
    }

    private static ProblemDetails parseProblem(okhttp3.ResponseBody body) {
        if (body == null) return null;
        try {
            String json = body.string();
            if (json == null || json.trim().isEmpty()) return null;
            return new Gson().fromJson(json, ProblemDetails.class);
        } catch (Exception e) {
            return null;
        }
    }
}
