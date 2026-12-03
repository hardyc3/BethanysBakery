package com.bethanysbakery.admin.core.network;

import java.security.KeyStore;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.CertificatePinner;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;

/**
 * Builds the pairing (no client cert) and post-pairing (mTLS) clients with identical policy.
 * Pure JVM: Android-specific key/trust material is injected so TLS behavior is testable.
 */
public final class AdminHttpClientFactory {
    private final Supplier<String> requestId;
    private final Consumer<String> log;

    public AdminHttpClientFactory() {
        this(() -> UUID.randomUUID().toString(), message -> { });
    }

    public AdminHttpClientFactory(Supplier<String> requestId, Consumer<String> log) {
        this.requestId = requestId;
        this.log = log;
    }

    public OkHttpClient create(HttpUrl apiUrl, List<String> pins, boolean pinningEnabled,
                               String deviceApiKey, KeyManager[] keyManagers,
                               X509TrustManager trustManager, String appVersion) {
        return create(apiUrl, pins, pinningEnabled, deviceApiKey, keyManagers, trustManager,
                appVersion, null, null);
    }

    public OkHttpClient create(HttpUrl apiUrl, List<String> pins, boolean pinningEnabled,
                               String deviceApiKey, KeyManager[] keyManagers,
                               X509TrustManager trustManager, String appVersion,
                               BearerInterceptor bearer, RefreshAuthenticator authenticator) {
        if (pinningEnabled && pins.size() < 2) {
            throw new IllegalArgumentException(
                    "Certificate pinning needs a primary and a backup SPKI SHA-256 pin");
        }
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofSeconds(30))
                .writeTimeout(Duration.ofSeconds(30))
                .addInterceptor(chain -> {
                    String id = requestId.get();
                    okhttp3.Request request = chain.request().newBuilder()
                            .header("Accept", "application/json")
                            .header("X-App-Version", appVersion)
                            .header("X-Request-Id", id)
                            .build();
                    if (deviceApiKey != null) {
                        request = request.newBuilder().header("X-Device-Key", deviceApiKey).build();
                    }
                    // Never log headers or bodies: they carry the device key and pairing code.
                    HttpUrl url = request.url();
                    log.accept("request id=" + id + " " + request.method() + " " +
                            url.scheme() + "://" + url.host() + url.encodedPath());
                    return chain.proceed(request);
                });

        if (keyManagers != null) {
            X509TrustManager effectiveTrust = trustManager != null ? trustManager : defaultTrustManager();
            builder.sslSocketFactory(defaultSslSocketFactory(keyManagers, effectiveTrust), effectiveTrust);
        }
        if (pinningEnabled) {
            CertificatePinner.Builder pinner = new CertificatePinner.Builder();
            for (String pin : pins) pinner.add(apiUrl.host(), pin);
            builder.certificatePinner(pinner.build());
        }
        if (bearer != null) builder.addInterceptor(bearer);
        if (authenticator != null) builder.authenticator(authenticator);
        return builder.build();
    }

    public OkHttpClient create(HttpUrl apiUrl, List<String> pins, boolean pinningEnabled,
                               String deviceApiKey, String appVersion) {
        return create(apiUrl, pins, pinningEnabled, deviceApiKey, null, null, appVersion);
    }

    private static SSLSocketFactory defaultSslSocketFactory(KeyManager[] keyManagers,
                                                            X509TrustManager trustManager) {
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers, new TrustManager[]{trustManager}, null);
            return context.getSocketFactory();
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialise TLS", e);
        }
    }

    private static X509TrustManager defaultTrustManager() {
        try {
            TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init((KeyStore) null);
            return Arrays.stream(factory.getTrustManagers())
                    .filter(X509TrustManager.class::isInstance)
                    .map(X509TrustManager.class::cast)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No X509 trust manager available"));
        } catch (Exception e) {
            throw new IllegalStateException("Could not load system trust managers", e);
        }
    }
}
