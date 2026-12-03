package com.bethanysbakery.admin.core.network;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.PairedDevice;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;
import com.bethanysbakery.admin.core.storage.TokenStore;
import com.bethanysbakery.admin.feature.pairing.PairingUrlValidator;
import com.bethanysbakery.admin.feature.pairing.UnpairUseCase;

import com.google.gson.Gson;

import javax.inject.Inject;
import javax.inject.Singleton;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Retrofit client for post-pairing A2+ calls: mTLS, device key header, bearer token, and pinning. */
@Singleton
public final class AuthenticatedApiProvider {
    private final AdminBuildConfig config;
    private final AdminHttpClientFactory factory;
    private final TrustedCaProvider trust;
    private final DeviceKeyManager keys;
    private final PairedDeviceStore store;
    private final DeviceApiKeyProvider deviceKey;
    private final UnpairUseCase unpair;
    private final TokenStore tokenStore;
    private final Gson gson;

    private volatile AdminApi api;

    @Inject
    public AuthenticatedApiProvider(AdminBuildConfig config, AdminHttpClientFactory factory,
                                    TrustedCaProvider trust, DeviceKeyManager keys,
                                    PairedDeviceStore store, DeviceApiKeyProvider deviceKey,
                                    UnpairUseCase unpair, TokenStore tokenStore, Gson gson) {
        this.config = config;
        this.factory = factory;
        this.trust = trust;
        this.keys = keys;
        this.store = store;
        this.deviceKey = deviceKey;
        this.unpair = unpair;
        this.tokenStore = tokenStore;
        this.gson = gson;
    }

    public AdminApi adminApi() {
        if (api != null) return api;
        PairedDevice paired = store.load();
        if (paired == null) throw new IllegalStateException("Device is not paired");
        if (!PairingUrlValidator.isValid(paired.getApiUrl(), PairingUrlValidator.Endpoint.API, config)) {
            safeUnpair();
            throw new IllegalStateException("Stored API URL is not allowed for this build");
        }
        deviceKey.set(paired.getApiKey());
        HttpUrl apiUrl = HttpUrl.parse(paired.getApiUrl());
        if (apiUrl == null) throw new IllegalStateException("Stored API URL is malformed");
        OkHttpClient client = factory.create(
                apiUrl, config.getPins(), config.isPinningEnabled(), paired.getApiKey(),
                new javax.net.ssl.KeyManager[]{
                        new ClientCertificateKeyManager(keys.privateKey(), keys.certificateChain())
                },
                trust.trustManager(), config.getAppVersion(),
                new BearerInterceptor(tokenStore::accessToken),
                new RefreshAuthenticator(
                        () -> {
                            AdminTokens tokens = tokenStore.load();
                            if (tokens == null || tokens.refreshToken == null) {
                                throw new IllegalStateException("No refresh token");
                            }
                            return adminApi().refreshAdminSession(
                                    new RefreshRequest(tokens.refreshToken)).execute().body();
                        },
                        tokenStore::accessToken,
                        this::onRefreshFailed));
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(HttpUrlExt.asApiBaseUrl(apiUrl))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build();
        api = retrofit.create(AdminApi.class);
        return api;
    }

    /** Refresh failed: clear tokens so the UI routes to login. */
    private void onRefreshFailed() {
        tokenStore.clear();
    }

    public String accessToken() {
        return tokenStore.accessToken();
    }

    private void safeUnpair() {
        try {
            unpair.invoke();
        } catch (IllegalStateException ignored) {
            // UnpairUseCase clears keys and API key even when a secret file delete fails.
        }
    }
}
