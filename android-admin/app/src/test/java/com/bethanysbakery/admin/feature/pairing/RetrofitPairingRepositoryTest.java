package com.bethanysbakery.admin.feature.pairing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.network.AdminHttpClientFactory;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;
import com.bethanysbakery.admin.core.security.KeyMaterial;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RetrofitPairingRepositoryTest {

    private static final String PAIR_RESPONSE = "{\"deviceId\":\"device-1\",\"apiKey\":\"api-key-1\","
            + "\"clientCertificatePem\":\"client-pem\",\"caCertificatePem\":\"ca-pem\","
            + "\"certificateExpiresAt\":\"2027-01-01T00:00:00Z\"}";

    private static final KeyMaterial KEY_MATERIAL = new KeyMaterial(
            "-----BEGIN PUBLIC KEY-----\nMFkw\n-----END PUBLIC KEY-----\n",
            "-----BEGIN CERTIFICATE REQUEST-----\nMIIB\n-----END CERTIFICATE REQUEST-----\n");

    private MockWebServer server;
    private RetrofitPairingRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        repository = new RetrofitPairingRepository(
                new AdminBuildConfig(
                        "https://bakery.cherry-home.com/admin/v1/devices/pair",
                        "https://bakery.cherry-home.com/admin/v1",
                        Arrays.asList("primary-pin", "backup-pin"),
                        false,
                        true,
                        Collections.emptyList(),
                        "1.0.0"),
                new AdminHttpClientFactory(() -> "fixed-request-id", message -> { }),
                new Gson());
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private PairingInput input() {
        return new PairingInput(
                server.url("/admin/v1/devices/pair"), server.url("/admin/v1/"), "code-123");
    }

    private void enqueueJson(int code, String contentType, String body) {
        server.enqueue(new MockResponse.Builder()
                .code(code)
                .addHeader("Content-Type", contentType)
                .body(body)
                .build());
    }

    @SuppressWarnings("unchecked")
    private static PairDeviceResponse successValue(ApiCallResult<PairDeviceResponse> result) {
        assertTrue(result instanceof ApiCallResult.Success);
        return ((ApiCallResult.Success<PairDeviceResponse>) result).getValue();
    }

    @SuppressWarnings("unchecked")
    private static ApiError failureError(ApiCallResult<PairDeviceResponse> result) {
        assertTrue(result instanceof ApiCallResult.Failure);
        return ((ApiCallResult.Failure<PairDeviceResponse>) result).getError();
    }

    @Test
    void successfulPairSendsContractFieldsAndReturnsCredentials() throws Exception {
        enqueueJson(201, "application/json", PAIR_RESPONSE);

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        assertTrue(result instanceof ApiCallResult.Success);
        PairDeviceResponse response = successValue(result);
        assertEquals("device-1", response.deviceId);
        assertEquals("api-key-1", response.apiKey);
        assertEquals("client-pem", response.clientCertificatePem);
        assertEquals("ca-pem", response.caCertificatePem);
        assertEquals("2027-01-01T00:00:00Z", response.certificateExpiresAt);

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/devices/pair", request.getUrl().encodedPath());
        assertEquals("application/json", request.getHeaders().get("Accept"));
        assertEquals("1.0.0", request.getHeaders().get("X-App-Version"));
        assertEquals("fixed-request-id", request.getHeaders().get("X-Request-Id"));
        assertFalse(request.getHeaders().get("X-Device-Key") != null, "Pairing must not send a device key");
        String body = request.getBody() == null ? "" : request.getBody().string(StandardCharsets.UTF_8);
        assertTrue(body.contains("\"pairingCode\":\"code-123\""));
        assertTrue(body.contains("\"deviceName\":\"Test Tablet\""));
        JsonObject fields = JsonParser.parseString(body).getAsJsonObject();
        assertEquals(KEY_MATERIAL.publicKeyPem, fields.get("publicKeyPem").getAsString());
        assertEquals(KEY_MATERIAL.csrPem, fields.get("csrPem").getAsString());
        assertTrue(body.contains("\"appVersion\":\"1.0.0\""));
    }

    @Test
    void invalidCodeMapsProblemDetailsToActionableError() throws Exception {
        enqueueJson(401, "application/problem+json",
                "{\"type\":\"about:blank\",\"title\":\"Unauthorized\",\"status\":401,"
                        + "\"detail\":\"Invalid pairing code\",\"code\":\"UNAUTHORIZED\","
                        + "\"requestId\":\"server-request-1\",\"errors\":[]}");

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        assertTrue(result instanceof ApiCallResult.Failure);
        ApiError error = failureError(result);
        assertEquals("UNAUTHORIZED", error.getCode());
        assertEquals(Integer.valueOf(401), error.getStatus());
        assertEquals("Invalid pairing code", error.getDetail());
        assertEquals("server-request-1", error.getRequestId());
    }

    @Test
    void rateLimitKeepsRetryAfter() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .code(429)
                .addHeader("Content-Type", "application/problem+json")
                .addHeader("Retry-After", "60")
                .body("{\"title\":\"Too Many Requests\",\"status\":429,\"code\":\"RATE_LIMITED\"}")
                .build());

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        ApiError error = failureError(result);
        assertEquals("RATE_LIMITED", error.getCode());
        assertEquals(Long.valueOf(60L), error.getRetryAfterSeconds());
    }

    @Test
    void activeDeviceConflictMapsToInvalidState() throws Exception {
        enqueueJson(409, "application/problem+json",
                "{\"title\":\"Conflict\",\"status\":409,\"code\":\"INVALID_STATE\","
                        + "\"detail\":\"Revoke the active device first\"}");

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        ApiError error = failureError(result);
        assertEquals("INVALID_STATE", error.getCode());
        assertEquals("Revoke the active device first", error.getDetail());
    }

    @Test
    void networkFailureMapsToNetworkUnavailable() throws Exception {
        PairingInput unreachableInput = input();
        server.close();

        ApiCallResult<PairDeviceResponse> result = repository.pair(unreachableInput, KEY_MATERIAL, "Test Tablet");

        ApiError error = failureError(result);
        assertEquals("NETWORK_UNAVAILABLE", error.getCode());
        assertTrue(!error.getTitle().isBlank());
    }

    @Test
    void productionStyleApiUrlWithoutTrailingSlashIsNormalized() throws Exception {
        enqueueJson(201, "application/json", PAIR_RESPONSE);
        PairingInput original = input();
        PairingInput noSlashInput =
                new PairingInput(original.getPairUrl(), server.url("/admin/v1"), original.getCode());

        ApiCallResult<PairDeviceResponse> result = repository.pair(noSlashInput, KEY_MATERIAL, "Test Tablet");

        assertTrue(result instanceof ApiCallResult.Success);
        assertEquals("/admin/v1/devices/pair", server.takeRequest().getUrl().encodedPath());
    }

    @Test
    void unexpectedResponseBodyMapsToErrorWithoutCredentials() throws Exception {
        enqueueJson(201, "application/json", "not-json");

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        assertTrue(result instanceof ApiCallResult.Failure);
        assertFalse(result instanceof ApiCallResult.Success);
    }

    @Test
    void incompleteSuccessMapsToFailureWithoutCredentials() throws Exception {
        enqueueJson(201, "application/json", "{\"deviceId\":\"device-1\",\"apiKey\":\"api-key-1\","
                + "\"caCertificatePem\":\"ca-pem\",\"certificateExpiresAt\":\"2027-01-01T00:00:00Z\"}");

        ApiCallResult<PairDeviceResponse> result = repository.pair(input(), KEY_MATERIAL, "Test Tablet");

        assertFalse(result instanceof ApiCallResult.Success);
        assertEquals("EMPTY_RESPONSE", failureError(result).getCode());
    }
}
