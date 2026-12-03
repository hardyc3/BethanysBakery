package com.bethanysbakery.admin.feature.pairing;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.network.DeviceApiKeyProvider;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.security.EncryptedFileStore;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.EncryptedTokenStore;
import com.bethanysbakery.admin.core.storage.PairedDevice;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;
import com.bethanysbakery.admin.core.storage.TokenStore;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.time.Instant;

@RunWith(AndroidJUnit4.class)
public class UnpairUseCaseInstrumentedTest {
    private static final String TEST_NAMESPACE = "unpair_test";

    @Test
    public void clearsKeysCertificatesApiKeyTokensAndMetadata() {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EncryptedFileStore secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        DeviceKeyManager keys = new DeviceKeyManager(secrets);
        PairedDeviceStore store = new PairedDeviceStore(context, secrets);
        TokenStore tokens = new EncryptedTokenStore(secrets);
        DeviceApiKeyProvider apiKey = new DeviceApiKeyProvider();
        UnpairUseCase unpair = new UnpairUseCase(store, keys, apiKey);

        keys.delete();
        store.clear();
        keys.getOrCreateKeyMaterial("Unpair Tablet");
        keys.storeCertificateChain("client-pem", "ca-pem");
        store.save(new PairedDevice(
                "device-1",
                "https://bakery.cherry-home.com/admin/v1",
                "api-key-secret",
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-11-25T00:00:00Z")));
        tokens.save(new AdminTokens("access", "refresh"));
        apiKey.set("api-key-secret");

        unpair.invoke();

        assertNull(store.load());
        assertNull(tokens.load());
        assertNull(secrets.read("api_key"));
        assertNull(secrets.read("client_cert_chain.pem"));
        assertFalse(keys.hasKeyPair());
        assertNull(apiKey.getApiKey());
    }

    @Test
    public void clearsKeyAndApiKeyEvenWhenSecretFileDeleteFails() throws Exception {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EncryptedFileStore secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        DeviceKeyManager keys = new DeviceKeyManager(secrets);
        PairedDeviceStore store = new PairedDeviceStore(context, secrets);
        DeviceApiKeyProvider apiKey = new DeviceApiKeyProvider();
        UnpairUseCase unpair = new UnpairUseCase(store, keys, apiKey);

        keys.delete();
        secrets.deleteAll();
        keys.getOrCreateKeyMaterial("Unpair Tablet");
        apiKey.set("api-key-secret");
        File blocked = new File(context.getFilesDir(), "encrypted_" + TEST_NAMESPACE + "/blocked");
        assertTrue(blocked.mkdirs());
        File child = new File(blocked, "child");
        assertTrue(child.createNewFile());

        try {
            unpair.invoke();
            fail("Expected the blocked directory delete to fail");
        } catch (IllegalStateException expected) {
            // Key and in-memory API key must still be cleared when storage cleanup fails.
        } finally {
            assertTrue(child.delete());
            assertTrue(blocked.delete());
            secrets.deleteAll();
        }

        assertFalse(keys.hasKeyPair());
        assertNull(apiKey.getApiKey());
        assertNull(store.load());
    }
}
