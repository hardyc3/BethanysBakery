package com.bethanysbakery.admin.core.network;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Arrays;

import javax.inject.Inject;
import javax.inject.Singleton;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/** System CAs plus an optional debug-only CA for local mTLS servers. */
@Singleton
public final class TrustedCaProvider {
    private final AdminBuildConfig config;

    @Inject
    public TrustedCaProvider(AdminBuildConfig config) {
        this.config = config;
    }

    public X509TrustManager trustManager() {
        if (!config.isDebug() || config.getTestCaPem().trim().isEmpty()) return null;
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidCAStore");
            keyStore.load(null);
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            java.util.Collection<? extends Certificate> certificates = factory.generateCertificates(
                    new ByteArrayInputStream(config.getTestCaPem().getBytes(StandardCharsets.UTF_8)));
            int index = 0;
            for (Certificate certificate : certificates) {
                keyStore.setCertificateEntry("admin_test_ca_" + index, certificate);
                index++;
            }
            TrustManagerFactory managerFactory =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            managerFactory.init(keyStore);
            return Arrays.stream(managerFactory.getTrustManagers())
                    .filter(X509TrustManager.class::isInstance)
                    .map(X509TrustManager.class::cast)
                    .findFirst()
                    .orElse(null);
        } catch (Exception e) {
            throw new IllegalStateException("Could not build the debug trust manager", e);
        }
    }
}
