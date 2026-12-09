package com.bethanysbakery.admin.core.security;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * AES-GCM files keyed by a non-exportable Android Keystore key.
 * Replaces EncryptedSharedPreferences; secrets never appear in metadata storage or logs.
 */
public final class EncryptedFileStore {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final File directory;
    private final String keyAlias;

    public EncryptedFileStore(Context context) {
        this(context, "admin_secrets");
    }

    public EncryptedFileStore(Context context, String nameSpace) {
        directory = new File(context.getFilesDir(), "encrypted_" + nameSpace);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create secret directory");
        }
        keyAlias = "aes_" + nameSpace;
        try {
            KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
            keyStore.load(null);
            if (!keyStore.containsAlias(keyAlias)) {
                KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                        keyAlias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setRandomizedEncryptionRequired(true)
                        .build();
                KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
                generator.init(spec);
                generator.generateKey();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialise the AES keystore key", e);
        }
    }

    public void write(String name, String value) {
        File file = fileFor(name);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keystoreKey());
            byte[] iv = cipher.getIV();
            if (iv == null || iv.length != IV_BYTES) {
                throw new IllegalStateException("Unexpected AES-GCM IV length");
            }
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(payload);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not write secret", e);
        }
    }

    public String read(String name) {
        File file = fileFor(name);
        if (!file.exists()) return null;
        try {
            byte[] bytes = readAll(file);
            if (bytes.length <= IV_BYTES) return null;
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keystoreKey(),
                    new GCMParameterSpec(TAG_BITS, Arrays.copyOfRange(bytes, 0, IV_BYTES)));
            return new String(cipher.doFinal(Arrays.copyOfRange(bytes, IV_BYTES, bytes.length)),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read secret", e);
        }
    }

    public boolean delete(String name) {
        return fileFor(name).delete();
    }

    public void deleteAll() {
        File[] files = directory.listFiles();
        if (files == null) return;
        IllegalStateException failure = null;
        for (File file : files) {
            if (!file.delete() && file.exists() && failure == null) {
                failure = new IllegalStateException("Could not delete secret file");
            }
        }
        if (failure != null) throw failure;
    }

    private static byte[] readAll(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }

    private SecretKey keystoreKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        return (SecretKey) keyStore.getKey(keyAlias, null);
    }

    private File fileFor(String name) {
        if (!name.matches("[a-zA-Z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid secret name");
        }
        return new File(directory, name);
    }
}
