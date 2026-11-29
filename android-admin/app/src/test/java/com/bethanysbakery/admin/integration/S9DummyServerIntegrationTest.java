package com.bethanysbakery.admin.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.network.AdminHttpClientFactory;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Happy-path integration coverage against the server-owned S9 dummy image.
 * Run with `./gradlew test -PincludeDockerIntegration=true --tests '*S9DummyServerIntegrationTest'`.
 */
@Tag("docker-integration")
class S9DummyServerIntegrationTest {

    private static final String IMAGE = "bethanys-bakery-dummy:a1-integration";
    private static final int API_PORT = 8080;
    private static final int MGMT_PORT = 9090;
    private static final String DEVICE_KEY = "dummy-device-key";
    private static final String ADMIN_EMAIL = "admin@dummy.local";
    private static final String ADMIN_PASSWORD = "DummyAdmin!234";
    private static final String ADMIN_TOTP_SECRET = "JBSWY3DPEHPK3PXP";
    private static final String CUSTOMER_EMAIL = "customer@dummy.local";
    private static final String CUSTOMER_OTP = "123456";

    private static final Gson JSON = new Gson();
    private static final MediaType JSON_MEDIA = MediaType.get("application/json");
    private static final ZoneId ZONE = ZoneId.of("America/Denver");
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private static GenericContainer<?> container;
    private static String apiBase;
    private static String managementBase;

    private static final class ResponsePayload {
        private final int status;
        private final String body;

        private ResponsePayload(int status, String body) {
            this.status = status;
            this.body = body;
        }

        private void requireOk() {
            if (status < 200 || status > 299) {
                throw new IllegalStateException("HTTP " + status + ": " + body);
            }
        }

        private JsonObject json() {
            return JsonParser.parseString(body).getAsJsonObject();
        }

        private String field(String name) {
            JsonElement element = json().get(name);
            if (element == null || !element.isJsonPrimitive()) {
                throw new IllegalStateException("Missing '" + name + "' in response: " + body);
            }
            return element.getAsString();
        }
    }

    private static final class SimpleCookieJar implements CookieJar {
        private final Map<String, List<Cookie>> cookies = new LinkedHashMap<>();

        @Override
        public void saveFromResponse(HttpUrl url, List<Cookie> newCookies) {
            Map<String, Cookie> byName = new LinkedHashMap<>();
            List<Cookie> existing = cookies.get(url.host());
            if (existing != null) {
                for (Cookie cookie : existing) {
                    byName.put(cookie.name(), cookie);
                }
            }
            for (Cookie cookie : newCookies) {
                if (cookie.expiresAt() <= System.currentTimeMillis()) {
                    byName.remove(cookie.name());
                } else {
                    byName.put(cookie.name(), cookie);
                }
            }
            cookies.put(url.host(), new ArrayList<>(byName.values()));
        }

        @Override
        public List<Cookie> loadForRequest(HttpUrl url) {
            List<Cookie> stored = cookies.get(url.host());
            return stored == null ? Collections.emptyList() : stored;
        }
    }

    private static final class BakeWindow {
        private final String bakeDate;
        private final String startAt;
        private final String endAt;

        private BakeWindow(String bakeDate, String startAt, String endAt) {
            this.bakeDate = bakeDate;
            this.startAt = startAt;
            this.endAt = endAt;
        }
    }

    @BeforeAll
    static void startServer() throws Exception {
        buildDummyImage();
        GenericContainer<?> dummy = new GenericContainer<>(DockerImageName.parse(IMAGE));
        dummy.withExposedPorts(API_PORT, MGMT_PORT);
        dummy.waitingFor(Wait.forHttp("/actuator/health/readiness")
                .forPort(MGMT_PORT)
                .forStatusCode(200)
                .withStartupTimeout(Duration.ofMinutes(3)));
        container = dummy;
        container.start();
        apiBase = "http://" + container.getHost() + ":" + container.getMappedPort(API_PORT);
        managementBase = "http://" + container.getHost() + ":" + container.getMappedPort(MGMT_PORT);
    }

    @AfterAll
    static void stopServer() {
        if (container != null) {
            container.stop();
        }
    }

    private static void buildDummyImage() throws Exception {
        String workingDir = Objects.requireNonNull(System.getProperty("user.dir"), "Missing user.dir");
        File serverDir = null;
        for (File dir = new File(workingDir).getAbsoluteFile(); dir != null; dir = dir.getParentFile()) {
            if (new File(dir, "server/Dockerfile").exists()) {
                serverDir = new File(dir, "server");
                break;
            }
        }
        if (serverDir == null) {
            throw new IllegalStateException("server/Dockerfile not found from " + workingDir);
        }
        Process process = new ProcessBuilder("docker", "build", "--target", "dummy", "-t", IMAGE, ".")
                .directory(serverDir)
                .redirectErrorStream(true)
                .start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append('\n');
            }
        }
        int exitCode = process.waitFor();
        assertEquals(0, exitCode, "docker build --target dummy failed:\n" + output);
    }

    private static String quote(String value) {
        return JSON.toJson(value);
    }

    private static OkHttpClient httpClient() {
        return new OkHttpClient.Builder().cookieJar(new SimpleCookieJar()).build();
    }

    private static ResponsePayload call(OkHttpClient client, String path) throws IOException {
        return call(client, path, "GET", null, Collections.emptyMap(), apiBase);
    }

    private static ResponsePayload call(OkHttpClient client, String path, String base) throws IOException {
        return call(client, path, "GET", null, Collections.emptyMap(), base);
    }

    private static ResponsePayload call(OkHttpClient client, String path, String method, String body,
                                        Map<String, String> headers) throws IOException {
        return call(client, path, method, body, headers, apiBase);
    }

    private static ResponsePayload call(OkHttpClient client, String path, String method, String body,
                                        Map<String, String> headers, String base) throws IOException {
        Request.Builder builder = new Request.Builder().url(base + path);
        for (Map.Entry<String, String> header : headers.entrySet()) {
            builder.header(header.getKey(), header.getValue());
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        RequestBody requestBody = RequestBody.create(body == null ? "" : body, JSON_MEDIA);
        Request request;
        switch (method) {
            case "GET":
                request = builder.get().build();
                break;
            case "POST":
                request = builder.post(requestBody).build();
                break;
            case "PUT":
                request = builder.put(requestBody).build();
                break;
            case "PATCH":
                request = builder.patch(requestBody).build();
                break;
            default:
                throw new IllegalStateException("Unsupported method: " + method);
        }
        try (Response response = client.newCall(request).execute()) {
            return new ResponsePayload(response.code(),
                    response.body() == null ? "" : response.body().string());
        }
    }

    private static ResponsePayload csrf(OkHttpClient client) throws IOException {
        ResponsePayload result = call(client, "/api/v1/auth/csrf");
        result.requireOk();
        return result;
    }

    private static ResponsePayload postJson(OkHttpClient client, String path, String body) throws IOException {
        return postJson(client, path, body, Collections.emptyMap(), apiBase);
    }

    private static ResponsePayload postJson(OkHttpClient client, String path, String body,
                                            Map<String, String> headers) throws IOException {
        return postJson(client, path, body, headers, apiBase);
    }

    private static ResponsePayload postJson(OkHttpClient client, String path, String body,
                                            Map<String, String> headers, String base) throws IOException {
        ResponsePayload result = call(client, path, "POST", body, headers, base);
        result.requireOk();
        return result;
    }

    private static String adminLogin() throws Exception {
        String body = "{\"email\":" + quote(ADMIN_EMAIL)
                + ",\"password\":" + quote(ADMIN_PASSWORD)
                + ",\"totpCode\":" + quote(totp(ADMIN_TOTP_SECRET)) + "}";
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-Device-Key", DEVICE_KEY);
        headers.put("CF-Connecting-IP", "127.0.0.1");
        ResponsePayload response = postJson(httpClient(), "/admin/v1/auth/login", body, headers);
        return response.field("accessToken");
    }

    private static Map<String, String> adminHeaders(String token) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer " + token);
        headers.put("X-Device-Key", DEVICE_KEY);
        return headers;
    }

    private static void authenticateCustomer(OkHttpClient client) throws Exception {
        Map<String, String> csrfHeader = Collections.singletonMap("X-CSRF-Token", csrf(client).field("token"));
        String challenge = postJson(client, "/api/v1/auth/otp/request",
                "{\"channel\":\"EMAIL\",\"destination\":" + quote(CUSTOMER_EMAIL) + "}",
                csrfHeader).field("challengeId");
        postJson(client, "/api/v1/auth/otp/verify",
                "{\"challengeId\":" + quote(challenge) + ",\"code\":" + quote(CUSTOMER_OTP) + "}");
    }

    private static BakeWindow bakeWindow() {
        LocalDate date = LocalDate.now(ZONE).plusDays(20);
        return new BakeWindow(
                date.toString(),
                ZonedDateTime.of(date, LocalTime.of(9, 0), ZONE).format(TIME_FORMAT),
                ZonedDateTime.of(date, LocalTime.of(11, 0), ZONE).format(TIME_FORMAT));
    }

    private static Map.Entry<String, String> seedCatalogAndOrder(OkHttpClient customer, String adminToken)
            throws Exception {
        Map<String, String> admin = adminHeaders(adminToken);
        BakeWindow window = bakeWindow();
        String templateId = postJson(httpClient(), "/admin/v1/item-templates",
                "{\"name\":\"Cinnamon Roll\",\"active\":true,\"allergenTags\":[\"gluten\"],"
                        + "\"customizationGroups\":[]}", admin).field("id");
        String menuId = postJson(httpClient(), "/admin/v1/menus",
                "{\"title\":\"A1 Docker Integration Menu\"}", admin).field("id");
        String dateId = postJson(httpClient(), "/admin/v1/menus/" + menuId + "/dates",
                "{\"bakeDate\":" + quote(window.bakeDate) + "}", admin).field("id");
        String windowId = postJson(httpClient(), "/admin/v1/menu-dates/" + dateId + "/pickup-windows",
                "{\"label\":\"Morning\",\"startAt\":" + quote(window.startAt)
                        + ",\"endAt\":" + quote(window.endAt) + ",\"maxOrders\":10}", admin).field("id");
        String offeringId = postJson(httpClient(), "/admin/v1/menu-dates/" + dateId + "/offerings",
                "{\"itemTemplateId\":" + quote(templateId)
                        + ",\"priceCents\":650,\"quantityLimit\":20,"
                        + "\"windowIds\":[" + quote(windowId) + "]}", admin).field("id");
        postJson(httpClient(), "/admin/v1/menus/" + menuId + "/publish",
                "{\"notificationEnabled\":true}", admin);
        ResponsePayload order = postJson(customer, "/api/v1/orders",
                "{\"menuDateId\":" + quote(dateId)
                        + ",\"pickupWindowId\":" + quote(windowId)
                        + ",\"idempotency_key\":\"a1-docker-integration-1\",\"items\":"
                        + "[{\"offeringId\":" + quote(offeringId) + ",\"quantity\":2}]}",
                Collections.singletonMap("X-CSRF-Token", csrf(customer).field("token")));
        return new AbstractMap.SimpleEntry<>(menuId, order.field("id"));
    }

    private static String totp(String secret) throws Exception {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        String base32 = secret.toUpperCase(Locale.ROOT);
        while (base32.endsWith("=")) {
            base32 = base32.substring(0, base32.length() - 1);
        }
        StringBuilder bits = new StringBuilder(base32.length() * 5);
        for (int i = 0; i < base32.length(); i++) {
            String binary = Integer.toBinaryString(alphabet.indexOf(base32.charAt(i)));
            for (int pad = binary.length(); pad < 5; pad++) {
                bits.append('0');
            }
            bits.append(binary);
        }
        byte[] key = new byte[bits.length() / 8];
        for (int i = 0; i < key.length; i++) {
            key[i] = (byte) Integer.parseInt(bits.substring(i * 8, i * 8 + 8), 2);
        }
        long counter = System.currentTimeMillis() / 1000 / 30;
        byte[] message = ByteBuffer.allocate(8).putLong(counter).array();
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] digest = mac.doFinal(message);
        int offset = digest[digest.length - 1] & 0x0f;
        int value = ((digest[offset] & 0x7f) << 24)
                | ((digest[offset + 1] & 0xff) << 16)
                | ((digest[offset + 2] & 0xff) << 8)
                | (digest[offset + 3] & 0xff);
        return String.format(Locale.ROOT, "%06d", value % 1_000_000);
    }

    @Test
    void dummyContainerServesReadinessAndPublicConfig() throws Exception {
        ResponsePayload readiness = call(httpClient(), "/actuator/health/readiness", "GET", null,
                Collections.emptyMap(), managementBase);
        readiness.requireOk();
        assertEquals("UP", readiness.field("status"));

        ResponsePayload config = call(httpClient(), "/api/v1/config");
        config.requireOk();
        assertEquals("Dummy Bakery", config.field("bakeryName"));
    }

    @Test
    void customerAndAdminCompleteAnOrderHappyPathThroughTheRealApi() throws Exception {
        OkHttpClient customer = httpClient();
        authenticateCustomer(customer);
        String profileCsrf = csrf(customer).field("token");
        call(customer, "/api/v1/me", "PATCH", "{\"name\":\"A1 Docker Integration Customer\"}",
                Collections.singletonMap("X-CSRF-Token", profileCsrf)).requireOk();
        call(customer, "/api/v1/me/notification-preferences", "PUT",
                "{\"smsConsent\":true,\"preferences\":[{\"eventType\":\"MENU_PUBLISHED\","
                        + "\"emailEnabled\":true,\"smsEnabled\":false}]}",
                Collections.singletonMap("X-CSRF-Token", profileCsrf)).requireOk();

        String adminToken = adminLogin();
        Map.Entry<String, String> seeded = seedCatalogAndOrder(customer, adminToken);
        call(httpClient(), "/admin/v1/orders/" + seeded.getValue(), "GET", null,
                adminHeaders(adminToken)).requireOk();

        JsonObject preview = postJson(httpClient(),
                "/admin/v1/notifications/recipient-preview?page=0&size=20",
                "{\"eventType\":\"MENU_PUBLISHED\",\"entityType\":\"MENU\",\"entityId\":"
                        + quote(seeded.getKey()) + "}",
                adminHeaders(adminToken)).json();
        assertNotNull(preview.get("items").getAsJsonArray());
    }

    @Test
    void a1PairedClientReadsDevicesFromTheRealServer() throws Exception {
        String adminToken = adminLogin();
        HttpUrl baseUrl = Objects.requireNonNull(HttpUrl.parse(apiBase + "/admin/v1/"));
        OkHttpClient client = new AdminHttpClientFactory(() -> "a1-docker-integration", message -> { })
                .create(baseUrl, Collections.emptyList(), false, DEVICE_KEY, "1.0.0")
                .newBuilder()
                .addInterceptor(chain -> chain.proceed(chain.request().newBuilder()
                        .header("Authorization", "Bearer " + adminToken)
                        .build()))
                .build();
        AdminApi api = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(JSON))
                .build()
                .create(AdminApi.class);

        retrofit2.Response<List<AdminDeviceSummary>> response = api.devices().execute();
        assertTrue(response.isSuccessful(), "devices call failed with HTTP " + response.code());
        List<AdminDeviceSummary> devices = response.body();

        assertTrue(devices != null && !devices.isEmpty(), "Dummy image must seed at least one paired device");
        assertTrue(devices.stream().anyMatch(device -> "ANDROID".equals(device.platform)),
                "Dummy image must seed an Android device");
    }
}
