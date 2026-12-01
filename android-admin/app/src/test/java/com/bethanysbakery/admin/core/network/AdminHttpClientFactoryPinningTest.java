package com.bethanysbakery.admin.core.network;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;

import okhttp3.CertificatePinner;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;

import org.junit.jupiter.api.Test;

class AdminHttpClientFactoryPinningTest {

    private final AdminHttpClientFactory factory =
            new AdminHttpClientFactory(() -> "request-1", message -> { });
    private final HttpUrl apiUrl = Objects.requireNonNull(
            HttpUrl.parse("https://bakery.cherry-home.com/admin/v1/"));

    @Test
    void releaseConfigRequiresPrimaryAndBackupPins() {
        assertThrows(IllegalArgumentException.class, () -> new AdminBuildConfig(
                "https://bakery.cherry-home.com/admin/v1/devices/pair",
                "https://bakery.cherry-home.com/admin/v1",
                Collections.singletonList("only-one"),
                true,
                false,
                Collections.emptyList(),
                "1.0.0"));
    }

    @Test
    void clientFactoryRequiresTwoPinsWhenPinningEnabled() {
        assertThrows(IllegalArgumentException.class,
                () -> factory.create(apiUrl, Collections.singletonList("only-one"), true, null, "1.0.0"));
    }

    @Test
    void primaryAndBackupPinsAreInstalledForTheApiHost() {
        OkHttpClient client = factory.create(
                apiUrl, Arrays.asList("sha256/primary", "sha256/backup"), true, null, "1.0.0");

        CertificatePinner pinner = client.certificatePinner();
        assertEquals(2, pinner.findMatchingPins(apiUrl.host()).size());
    }

    @Test
    void pinningCanBeDisabledExplicitlyInDebug() {
        OkHttpClient client = factory.create(apiUrl, Collections.emptyList(), false, null, "1.0.0");

        assertDoesNotThrow(() -> client.certificatePinner().check(apiUrl.host(), Collections.emptyList()));
    }
}
