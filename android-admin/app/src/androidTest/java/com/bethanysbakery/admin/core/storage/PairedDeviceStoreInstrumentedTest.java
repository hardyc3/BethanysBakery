package com.bethanysbakery.admin.core.storage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.security.EncryptedFileStore;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@RunWith(AndroidJUnit4.class)
public class PairedDeviceStoreInstrumentedTest {
    private static final String TEST_NAMESPACE = "paired_device_test";

    private EncryptedFileStore secrets;
    private PairedDeviceStore store;
    private android.content.Context context;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        store = new PairedDeviceStore(context, secrets);
        store.clear();
    }

    @After
    public void tearDown() {
        store.clear();
    }

    @Test
    public void persistsMetadataAndEncryptedApiKeyAcrossLoads() throws Exception {
        String apiKey = "api-key-secret-value";
        PairedDevice paired = new PairedDevice(
                "device-1",
                "https://bakery.cherry-home.com/admin/v1",
                apiKey,
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-11-25T00:00:00Z"));

        store.save(paired);

        PairedDevice loaded = store.load();
        assertNotNull(loaded);
        assertEquals(paired, loaded);
        File prefs = new File(context.getFilesDir(), "shared_prefs/paired_device.xml");
        // SharedPreferences.apply() writes the file asynchronously.
        for (int attempt = 0; attempt < 100 && !prefs.exists(); attempt++) {
            Thread.sleep(20);
        }
        assertTrue("SharedPreferences metadata file must exist", prefs.exists());
        assertFalse(new String(readAll(prefs), StandardCharsets.ISO_8859_1).contains(apiKey));
    }

    @Test
    public void clearRemovesAllPairingState() {
        store.save(new PairedDevice(
                "device-1",
                "https://bakery.cherry-home.com/admin/v1",
                "api-key-secret-value",
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-11-25T00:00:00Z")));

        store.clear();

        assertNull(store.load());
    }

    private static byte[] readAll(File file) throws IOException {
        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }
}
