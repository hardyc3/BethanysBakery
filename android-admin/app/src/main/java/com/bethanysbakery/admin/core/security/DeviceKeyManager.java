package com.bethanysbakery.admin.core.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.bouncycastle.util.io.pem.PemObject;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.ArrayList;
import java.util.List;

import javax.security.auth.x500.X500Principal;

public final class DeviceKeyManager {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "device_key";
    private static final String CERT_CHAIN_FILE = "client_cert_chain.pem";

    private final EncryptedFileStore secrets;

    public DeviceKeyManager(EncryptedFileStore secrets) {
        this.secrets = secrets;
    }

    public KeyMaterial getOrCreateKeyMaterial(String deviceName) {
        ensureKeyPair();
        KeyStore.PrivateKeyEntry entry = privateEntry();
        X500Name subject = new X500Name("CN=" + sanitizeName(deviceName) + ",O=Bethanys Bakery");
        org.bouncycastle.pkcs.PKCS10CertificationRequest csr;
        try {
            csr = new JcaPKCS10CertificationRequestBuilder(subject, entry.getCertificate().getPublicKey())
                    .build(new JcaContentSignerBuilder("SHA256withECDSA").build(entry.getPrivateKey()));
        } catch (Exception e) {
            throw new IllegalStateException("Could not build the device CSR", e);
        }
        return new KeyMaterial(
                toPem("PUBLIC KEY", entry.getCertificate().getPublicKey().getEncoded()),
                toPem("CERTIFICATE REQUEST", encoded(csr)));
    }

    public void storeCertificateChain(String clientCertificatePem, String caCertificatePem) {
        secrets.write(CERT_CHAIN_FILE, clientCertificatePem + "\n" + caCertificatePem);
    }

    public X509Certificate[] certificateChain() {
        String pem = secrets.read(CERT_CHAIN_FILE);
        if (pem == null) throw new IllegalStateException("No client certificate stored");
        try {
            java.util.Collection<? extends Certificate> certificates = CertificateFactory.getInstance("X.509")
                    .generateCertificates(new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8)));
            List<X509Certificate> chain = new ArrayList<>();
            for (Certificate certificate : certificates) {
                if (certificate instanceof X509Certificate) chain.add((X509Certificate) certificate);
            }
            return chain.toArray(new X509Certificate[0]);
        } catch (Exception e) {
            throw new IllegalStateException("Could not load the client certificate chain", e);
        }
    }

    public PrivateKey privateKey() {
        return privateEntry().getPrivateKey();
    }

    public boolean hasKeyPair() {
        try {
            return keyStore().containsAlias(KEY_ALIAS);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read Android KeyStore", e);
        }
    }

    public void delete() {
        try {
            KeyStore keyStore = keyStore();
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS);
        } catch (Exception e) {
            throw new IllegalStateException("Could not delete the device key", e);
        }
        secrets.delete(CERT_CHAIN_FILE);
    }

    private static KeyStore keyStore() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        return keyStore;
    }

    private void ensureKeyPair() {
        if (hasKeyPair()) return;
        try {
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                    .setCertificateSubject(new X500Principal("CN=Bethany's Bakery Admin Device"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build();
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE);
            generator.initialize(spec);
            generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("Could not create the device key pair", e);
        }
    }

    private KeyStore.PrivateKeyEntry privateEntry() {
        try {
            KeyStore.Entry entry = keyStore().getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.PrivateKeyEntry) return (KeyStore.PrivateKeyEntry) entry;
        } catch (Exception e) {
            throw new IllegalStateException("Could not read the device key", e);
        }
        throw new IllegalStateException("Device key missing");
    }

    private static String toPem(String label, byte[] encoded) {
        StringWriter writer = new StringWriter();
        try (JcaPEMWriter pem = new JcaPEMWriter(writer)) {
            pem.writeObject(new PemObject(label, encoded));
        } catch (Exception e) {
            throw new IllegalStateException("Could not encode PEM", e);
        }
        return writer.toString();
    }

    private static byte[] encoded(org.bouncycastle.pkcs.PKCS10CertificationRequest csr) {
        try {
            return csr.getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Could not encode CSR", e);
        }
    }

    private static String sanitizeName(String value) {
        String sanitized = value.replaceAll("[^A-Za-z0-9 _-]", "");
        sanitized = sanitized.length() > 60 ? sanitized.substring(0, 60) : sanitized;
        return sanitized.trim().isEmpty() ? "Admin Device" : sanitized;
    }
}
