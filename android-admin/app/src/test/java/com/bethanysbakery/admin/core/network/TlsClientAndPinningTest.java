package com.bethanysbakery.admin.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.KeyManager;
import javax.net.ssl.X509TrustManager;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import okhttp3.CertificatePinner;
import okhttp3.Handshake;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.tls.HandshakeCertificates;
import okhttp3.tls.HeldCertificate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TlsClientAndPinningTest {

    private MockWebServer server;
    private HeldCertificate serverCertificate;
    private HeldCertificate clientCertificate;
    private HttpUrl apiUrl;

    @BeforeEach
    void setUp() throws Exception {
        serverCertificate = new HeldCertificate.Builder()
                .commonName("localhost")
                .addSubjectAlternativeName("localhost")
                .ecdsa256()
                .build();
        clientCertificate = new HeldCertificate.Builder().commonName("admin-device").ecdsa256().build();

        HandshakeCertificates serverTls = new HandshakeCertificates.Builder()
                .heldCertificate(serverCertificate)
                .addTrustedCertificate(clientCertificate.certificate())
                .build();
        server = new MockWebServer();
        server.useHttps(serverTls.sslSocketFactory());
        server.requireClientAuth();
        server.start();
        apiUrl = server.url("/admin/v1/");
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private OkHttpClient client(List<String> pins) {
        X509TrustManager trustManager = new HandshakeCertificates.Builder()
                .addTrustedCertificate(serverCertificate.certificate())
                .build()
                .trustManager();
        return new AdminHttpClientFactory(() -> "tls-request-id", message -> { }).create(
                apiUrl,
                pins,
                true,
                "dummy-device-key",
                new KeyManager[]{
                        new ClientCertificateKeyManager(
                                clientCertificate.keyPair().getPrivate(),
                                new X509Certificate[]{clientCertificate.certificate()})
                },
                trustManager,
                "1.0.0");
    }

    private Request request() {
        return new Request.Builder().url(server.url("/admin/v1/devices")).build();
    }

    private void enqueue() {
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body("{}")
                .build());
    }

    @Test
    void pairedClientPresentsCertificateAndDeviceKeyHeader() throws Exception {
        enqueue();
        try (Response response = client(Arrays.asList(
                CertificatePinner.pin(serverCertificate.certificate()), "sha256/backup"))
                .newCall(request()).execute()) {
            assertEquals(200, response.code());
        }

        RecordedRequest recorded = server.takeRequest();
        assertEquals("dummy-device-key", recorded.getHeaders().get("X-Device-Key"));
        assertEquals("1.0.0", recorded.getHeaders().get("X-App-Version"));
        assertEquals("application/json", recorded.getHeaders().get("Accept"));
        assertEquals("tls-request-id", recorded.getHeaders().get("X-Request-Id"));
        Handshake handshake = recorded.getHandshake();
        assertTrue(handshake != null && handshake.peerCertificates().stream()
                        .anyMatch(certificate -> certificate.equals(clientCertificate.certificate())),
                "Server must receive the client certificate");
    }

    @Test
    void backupPinSucceedsAfterPrimaryRotation() throws Exception {
        enqueue();
        List<String> backupOnly = Arrays.asList(
                "sha256/rotated-out-primary",
                CertificatePinner.pin(serverCertificate.certificate()));

        try (Response response = client(backupOnly).newCall(request()).execute()) {
            assertEquals(200, response.code());
        }
    }

    @Test
    void pinMismatchSurfacesTlsPinningFailure() throws Exception {
        enqueue();
        HeldCertificate wrongBackup = new HeldCertificate.Builder().commonName("other").ecdsa256().build();
        Throwable failure = null;
        try {
            try (Response ignored = client(Arrays.asList(
                    CertificatePinner.pin(clientCertificate.certificate()),
                    CertificatePinner.pin(wrongBackup.certificate())))
                    .newCall(request()).execute()) {
                // The request is expected to fail pinning validation.
            }
        } catch (Throwable throwable) {
            failure = throwable;
        }

        assertNotNull(failure);
        ApiError error = ApiErrorMapper.fromThrowable(failure);
        assertEquals("TLS_PINNING_FAILED", error.getCode());
    }
}
