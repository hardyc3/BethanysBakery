package com.bethanysbakery.admin.feature.pairing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.DeviceApiKeyProvider;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.security.EncryptedFileStore;
import com.bethanysbakery.admin.core.security.KeyMaterial;
import com.bethanysbakery.admin.core.storage.PairedDevice;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;

@RunWith(AndroidJUnit4.class)
public class PairingViewModelFailureTest {
    private static final String TEST_NAMESPACE = "pairing_vm_failure_test";

    private EncryptedFileStore secrets;
    private DeviceKeyManager keys;
    private DeviceApiKeyProvider apiKey;

    @After
    public void tearDown() {
        if (secrets != null) secrets.deleteAll();
        if (keys != null) keys.delete();
        if (apiKey != null) apiKey.clear();
    }

    @Test
    public void failedPairingClearsAllCredentialsAndShowsActionableError() {
        runOnMainSync(() -> {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        keys = new DeviceKeyManager(secrets);
        PairedDeviceStore store = new PairedDeviceStore(context, secrets);
        apiKey = new DeviceApiKeyProvider();
        UnpairUseCase unpair = new UnpairUseCase(store, keys, apiKey);
        AdminBuildConfig config = new AdminBuildConfig(
                "https://bakery.cherry-home.com/admin/v1/devices/pair",
                "https://bakery.cherry-home.com/admin/v1",
                Arrays.asList("sha256/primary", "sha256/backup"),
                true,
                false,
                Collections.emptyList(),
                "1.0.0");
        PairingRepository repository = new PairingRepository() {
            @Override
            public ApiCallResult<PairDeviceResponse> pair(PairingInput input, KeyMaterial keyMaterial,
                                                          String deviceName) {
                return new ApiCallResult.Failure<PairDeviceResponse>(
                        new ApiError("UNAUTHORIZED", 401, "Unauthorized", "Invalid pairing code"));
            }
        };
        secrets.deleteAll();
        store.clear();
        keys.delete();

        // Direct executor and UI poster make the whole pairing flow synchronous.
        PairingViewModel viewModel = new PairingViewModel(
                config, repository, keys, store, apiKey, unpair,
                Runnable::run, PairingViewModel.UiPoster.direct());

        keys.getOrCreateKeyMaterial("Old Tablet");
        keys.storeCertificateChain("client-pem", "ca-pem");
        store.save(new PairedDevice(
                "old-device",
                config.getAdminApiUrl(),
                "old-api-key",
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-11-25T00:00:00Z")));
        apiKey.set("old-api-key");

        viewModel.onQrScanned(qrPayload(config));
        PairingUiState state = viewModel.getStateValue();

        assertNotNull(state);
        assertTrue(state.getMessage().contains("pairing code"));
        assertEquals("", state.getCode());
        assertFalse(state.isPairing());
        assertNull(store.load());
        assertNull(secrets.read("api_key"));
        assertNull(secrets.read("client_cert_chain.pem"));
        assertFalse(keys.hasKeyPair());
        assertNull(apiKey.getApiKey());
        });
    }

    @Test
    public void incompleteSuccessClearsAllCredentialsAndShowsRetry() {
        runOnMainSync(() -> {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        keys = new DeviceKeyManager(secrets);
        PairedDeviceStore store = new PairedDeviceStore(context, secrets);
        apiKey = new DeviceApiKeyProvider();
        UnpairUseCase unpair = new UnpairUseCase(store, keys, apiKey);
        AdminBuildConfig config = new AdminBuildConfig(
                "https://bakery.cherry-home.com/admin/v1/devices/pair",
                "https://bakery.cherry-home.com/admin/v1",
                Arrays.asList("sha256/primary", "sha256/backup"),
                true,
                false,
                Collections.emptyList(),
                "1.0.0");
        PairingRepository repository = (input, keyMaterial, deviceName) ->
                new ApiCallResult.Success<>(new PairDeviceResponse(
                        "device-1", "new-api-key", null, "ca-pem", "2027-01-01T00:00:00Z"));

        secrets.deleteAll();
        store.clear();
        keys.delete();
        keys.getOrCreateKeyMaterial("Old Tablet");
        keys.storeCertificateChain("client-pem", "ca-pem");
        store.save(new PairedDevice(
                "old-device",
                config.getAdminApiUrl(),
                "old-api-key",
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-11-25T00:00:00Z")));
        apiKey.set("old-api-key");

        PairingViewModel viewModel = new PairingViewModel(
                config, repository, keys, store, apiKey, unpair,
                Runnable::run, PairingViewModel.UiPoster.direct());
        viewModel.onQrScanned(qrPayload(config));
        PairingUiState state = viewModel.getStateValue();

        assertNotNull(state);
        assertTrue(state.getMessage().contains("incomplete"));
        assertEquals("", state.getCode());
        assertFalse(state.isPairing());
        assertNull(store.load());
        assertNull(secrets.read("api_key"));
        assertNull(secrets.read("client_cert_chain.pem"));
        assertFalse(keys.hasKeyPair());
        assertNull(apiKey.getApiKey());
        });
    }

    @Test
    public void failedPairingShowsErrorEvenWhenSecretDeleteFails() {
        runOnMainSync(() -> {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        keys = new DeviceKeyManager(secrets);
        PairedDeviceStore store = new PairedDeviceStore(context, secrets);
        apiKey = new DeviceApiKeyProvider();
        UnpairUseCase unpair = new UnpairUseCase(store, keys, apiKey);
        AdminBuildConfig config = new AdminBuildConfig(
                "https://bakery.cherry-home.com/admin/v1/devices/pair",
                "https://bakery.cherry-home.com/admin/v1",
                Arrays.asList("sha256/primary", "sha256/backup"),
                true,
                false,
                Collections.emptyList(),
                "1.0.0");
        PairingRepository repository = (input, keyMaterial, deviceName) ->
                new ApiCallResult.Failure<>(new ApiError(
                        "UNAUTHORIZED", 401, "Unauthorized", "Invalid pairing code"));

        secrets.deleteAll();
        store.clear();
        keys.delete();
        keys.getOrCreateKeyMaterial("Old Tablet");
        apiKey.set("old-api-key");
        File blocked = new File(context.getFilesDir(), "encrypted_" + TEST_NAMESPACE + "/blocked");
        assertTrue(blocked.mkdirs());
        File child = new File(blocked, "child");
        try {
            assertTrue(child.createNewFile());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }

        try {
            PairingViewModel viewModel = new PairingViewModel(
                    config, repository, keys, store, apiKey, unpair,
                    Runnable::run, PairingViewModel.UiPoster.direct());
            viewModel.onQrScanned(qrPayload(config));
            PairingUiState state = viewModel.getStateValue();

            assertNotNull(state);
            assertTrue(state.getMessage().contains("pairing code"));
            assertFalse(state.isPairing());
            assertNull(store.load());
            assertFalse(keys.hasKeyPair());
            assertNull(apiKey.getApiKey());
        } finally {
            assertTrue(child.delete());
            assertTrue(blocked.delete());
            secrets.deleteAll();
        }
        });
    }

    private static void runOnMainSync(Runnable work) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(work);
    }

    private static String qrPayload(AdminBuildConfig config) {
        return "{\"v\":1,\"pairUrl\":\"" + config.getPairUrl()
                + "\",\"apiUrl\":\"" + config.getAdminApiUrl()
                + "\",\"code\":\"expired-code\"}";
    }
}
