package com.bethanysbakery.admin.core.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

import okhttp3.tls.HeldCertificate;

@RunWith(AndroidJUnit4.class)
public class DeviceKeyManagerInstrumentedTest {
    private static final String TEST_NAMESPACE = "device_key_test";

    private DeviceKeyManager manager;
    private EncryptedFileStore secrets;

    @Before
    public void setUp() {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secrets = new EncryptedFileStore(context, TEST_NAMESPACE);
        manager = new DeviceKeyManager(secrets);
        manager.delete();
    }

    @After
    public void tearDown() {
        manager.delete();
        secrets.deleteAll();
    }

    @Test
    public void createsNonExportableEcP256KeyAndVerifiableCsr() throws Exception {
        KeyMaterial first = manager.getOrCreateKeyMaterial("Kitchen Tablet 1");
        KeyMaterial second = manager.getOrCreateKeyMaterial("Kitchen Tablet 1");

        assertEquals(first.publicKeyPem, second.publicKeyPem);
        assertTrue(manager.hasKeyPair());

        PrivateKey privateKey = manager.privateKey();
        assertEquals("EC", privateKey.getAlgorithm());
        assertNull("Private key must not be exportable", privateKey.getEncoded());

        java.security.PublicKey publicKey = KeyFactory.getInstance("EC").generatePublic(
                new X509EncodedKeySpec(Base64.getMimeDecoder().decode(stripPem(first.publicKeyPem))));
        for (KeyMaterial material : Arrays.asList(first, second)) {
            JcaPKCS10CertificationRequest csr =
                    new JcaPKCS10CertificationRequest(
                            Base64.getMimeDecoder().decode(stripPem(material.csrPem)));
            assertTrue(csr.isSignatureValid(new JcaContentVerifierProviderBuilder()
                    .build(publicKey)));
            assertTrue(csr.getSubject().toString().contains("CN=Kitchen Tablet 1"));
            assertNotNull(csr.getPublicKey());
        }
    }

    @Test
    public void storesAndLoadsClientCertificateChain() {
        HeldCertificate client = new HeldCertificate.Builder().commonName("admin-device").ecdsa256().build();
        HeldCertificate ca = new HeldCertificate.Builder().commonName("Bakery CA").ecdsa256().build();

        manager.storeCertificateChain(client.certificatePem(), ca.certificatePem());

        java.security.cert.X509Certificate[] chain = manager.certificateChain();
        assertEquals(2, chain.length);
        assertEquals(client.certificate(), chain[0]);
        assertEquals(ca.certificate(), chain[1]);
    }

    private static String stripPem(String pem) {
        StringBuilder result = new StringBuilder();
        for (String line : pem.split("\\n")) {
            if (!line.startsWith("-----")) result.append(line.trim());
        }
        return result.toString();
    }
}
