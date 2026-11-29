package com.bethanysbakery.admin.core.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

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

@RunWith(AndroidJUnit4.class)
public class EncryptedFileStoreInstrumentedTest {
    private static final String TEST_NAMESPACE = "secrets_test";

    private EncryptedFileStore store;
    private File directory;

    @Before
    public void setUp() {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        store = new EncryptedFileStore(context, TEST_NAMESPACE);
        directory = new File(context.getFilesDir(), "encrypted_" + TEST_NAMESPACE);
        store.deleteAll();
    }

    @After
    public void tearDown() {
        store.deleteAll();
    }

    @Test
    public void writesAndReadsSecretWithoutStoringPlaintext() throws Exception {
        String secret = "dummy-device-key-value";

        store.write("api_key", secret);

        assertEquals(secret, store.read("api_key"));
        byte[] raw = readAll(new File(directory, "api_key"));
        assertFalse(new String(raw, StandardCharsets.ISO_8859_1).contains(secret));
        assertTrue(raw.length > 12);
    }

    @Test
    public void deleteRemovesSecret() {
        store.write("api_key", "value");
        store.delete("api_key");

        assertNull(store.read("api_key"));
    }

    @Test
    public void rejectsUnsafeSecretNames() {
        Throwable failure = null;
        try {
            store.write("../leak", "value");
        } catch (Throwable throwable) {
            failure = throwable;
        }

        assertTrue(failure instanceof IllegalArgumentException);
    }

    @Test
    public void deleteAllAttemptsEveryFileAfterOneDeleteFails() throws Exception {
        store.write("api_key", "value");
        File blocked = new File(directory, "blocked");
        assertTrue(blocked.mkdirs());
        File child = new File(blocked, "child");
        assertTrue(child.createNewFile());

        try {
            store.deleteAll();
            fail("Expected the blocked directory delete to fail");
        } catch (IllegalStateException expected) {
            // The remaining files must still be removed before the failure is reported.
        } finally {
            assertTrue(child.delete());
            assertTrue(blocked.delete());
            store.deleteAll();
        }

        assertFalse(new File(directory, "api_key").exists());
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
