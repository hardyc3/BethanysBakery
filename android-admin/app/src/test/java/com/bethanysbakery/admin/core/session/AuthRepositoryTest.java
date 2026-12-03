package com.bethanysbakery.admin.core.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.network.AdminLoginRequest;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthRepositoryTest {

    private static final AdminSession SESSION = new AdminSession(
            "access-1", "refresh-1", 900, new AdminProfile("admin-1", "a@example.com", "Admin"));
    private static final Gson GSON = new Gson();
    private static final Type DEVICE_LIST_TYPE = new TypeToken<List<AdminDeviceSummary>>() {}.getType();

    private MockWebServer server;
    private AdminApi api;
    private FakeTokenStore tokenStore;
    private AuthRepository repository;
    private static AtomicInteger refreshCalls;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        refreshCalls = new AtomicInteger();
        tokenStore = new FakeTokenStore();
        server.setDispatcher(new TestDispatcher());
        server.start();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build();
        api = retrofit.create(AdminApi.class);
        repository = new AuthRepository(api, tokenStore);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void loginSuccessStoresTokensAndReturnsSession() {
        ApiCallResult<AdminSession> result = repository.login(new AdminLoginRequest(
                "a@example.com", "password", "123456", null, null));

        assertTrue(result instanceof ApiCallResult.Success);
        AdminSession value = ((ApiCallResult.Success<AdminSession>) result).getValue();
        assertEquals("access-1", value.accessToken);
        assertNotNull(tokenStore.load());
        assertEquals("access-1", tokenStore.load().accessToken);
        assertEquals("refresh-1", tokenStore.load().refreshToken);
    }

    @Test
    void invalidPasswordShowsGenericError() {
        ApiCallResult<AdminSession> result = repository.login(new AdminLoginRequest(
                "a@example.com", "wrong", null, null, null));

        assertTrue(result instanceof ApiCallResult.Failure);
        ApiError error = ((ApiCallResult.Failure<AdminSession>) result).getError();
        assertEquals("INVALID_CREDENTIALS", error.getCode());
        assertNull(tokenStore.load(), "no tokens stored on failed login");
    }

    @Test
    void lockedAccountShowsRemainingTime() {
        ApiCallResult<AdminSession> result = repository.login(new AdminLoginRequest(
                "a@example.com", "locked", null, null, null));

        assertTrue(result instanceof ApiCallResult.Failure);
        ApiError error = ((ApiCallResult.Failure<AdminSession>) result).getError();
        assertEquals("ACCOUNT_LOCKED", error.getCode());
        assertNull(error.getRetryAfterSeconds());
    }

    @Test
    void rateLimitKeepsRetryAfter() {
        ApiCallResult<AdminSession> result = repository.login(new AdminLoginRequest(
                "a@example.com", "rate", null, null, null));

        assertTrue(result instanceof ApiCallResult.Failure);
        ApiError error = ((ApiCallResult.Failure<AdminSession>) result).getError();
        assertEquals("RATE_LIMITED", error.getCode());
        assertEquals(Long.valueOf(30L), error.getRetryAfterSeconds());
    }

    @Test
    void networkFailureMapsToErrorWithoutStoringTokens() throws Exception {
        MockWebServer dead = new MockWebServer();
        dead.start();
        dead.close(); // unreachable
        AdminApi deadApi = new Retrofit.Builder()
                .baseUrl(dead.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build()
                .create(AdminApi.class);
        AuthRepository deadRepo = new AuthRepository(deadApi, tokenStore);
        ApiCallResult<AdminSession> result = deadRepo.login(new AdminLoginRequest(
                "a@example.com", "password", null, null, null));
        assertTrue(result instanceof ApiCallResult.Failure);
        assertNull(tokenStore.load());
    }

    @Test
    void refreshSuccessRotatesTokens() throws Exception {
        tokenStore.save(new AdminTokens("old-access", "refresh"));

        ApiCallResult<AdminSession> result = repository.refresh();

        assertTrue(result instanceof ApiCallResult.Success);
        assertEquals("access-1", tokenStore.load().accessToken);
        assertEquals("refresh-1", tokenStore.load().refreshToken);
    }

    @Test
    void refreshFailureClearsTokens() throws Exception {
        tokenStore.save(new AdminTokens("old-access", "old-refresh"));

        ApiCallResult<AdminSession> result = repository.refresh();

        assertTrue(result instanceof ApiCallResult.Failure);
        assertNull(tokenStore.load(), "tokens cleared on refresh failure");
    }

    @Test
    void concurrentRefreshesShareOneCall() throws Exception {
        tokenStore.save(new AdminTokens("access", "refresh"));
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    start.await();
                    ApiCallResult<AdminSession> result = repository.refresh();
                    if (!(result instanceof ApiCallResult.Success)) {
                        synchronized (errors) { errors.add(new IllegalStateException("not success")); }
                    }
                } catch (Throwable t) {
                    synchronized (errors) { errors.add(t); }
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        assertTrue(done.await(15, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, refreshCalls.get(), "only one refresh call for concurrent refreshes");
        assertTrue(errors.isEmpty(), "all refreshes should succeed: " + errors);
    }

    @Test
    void logoutClearsTokens() throws Exception {
        tokenStore.save(new AdminTokens("access", "refresh"));

        repository.logout();

        assertNull(tokenStore.load());
    }

    @Test
    void meReturnsProfileAndUpdatesLastCheck() throws Exception {
        ApiCallResult<AdminProfile> result = repository.me();

        assertTrue(result instanceof ApiCallResult.Success);
        assertEquals("Admin", ((ApiCallResult.Success<AdminProfile>) result).getValue().name);
        assertTrue(repository.lastMeCheck() > 0);
    }

    @Test
    void devicesReturnsList() throws Exception {
        ApiCallResult<List<AdminDeviceSummary>> result = repository.devices();

        assertTrue(result instanceof ApiCallResult.Success);
        assertEquals(1, ((ApiCallResult.Success<List<AdminDeviceSummary>>) result).getValue().size());
    }

    @Test
    void revokeReturnsSuccess() throws Exception {
        ApiCallResult<Void> result = repository.revoke("d-1");
        assertTrue(result instanceof ApiCallResult.Success);
    }

    private static final class TestDispatcher extends mockwebserver3.Dispatcher {
        @Override
        public mockwebserver3.MockResponse dispatch(RecordedRequest request) {
            String path = request.getUrl().encodedPath();
            mockwebserver3.MockResponse.Builder b = new mockwebserver3.MockResponse.Builder();
            if ("/auth/login".equals(path) && "POST".equals(request.getMethod())) {
                AdminLoginRequest req = GSON.fromJson(request.getBody().string(java.nio.charset.StandardCharsets.UTF_8), AdminLoginRequest.class);
                if ("a@example.com".equals(req.email) && "password".equals(req.password)) {
                    return b.code(200).addHeader("Content-Type", "application/json")
                            .body(GSON.toJson(SESSION)).build();
                }
                if ("locked".equals(req.password)) {
                    return b.code(423).addHeader("Content-Type", "application/problem+json")
                            .body("{\"title\":\"Locked\",\"status\":423,\"code\":\"ACCOUNT_LOCKED\"}").build();
                }
                if ("rate".equals(req.password)) {
                    return b.code(429).addHeader("Content-Type", "application/problem+json")
                            .addHeader("Retry-After", "30")
                            .body("{\"title\":\"Too Many Requests\",\"status\":429,\"code\":\"RATE_LIMITED\"}").build();
                }
                return b.code(401).addHeader("Content-Type", "application/problem+json")
                        .body("{\"title\":\"Unauthorized\",\"status\":401,\"code\":\"INVALID_CREDENTIALS\"}").build();
            }
            if ("/auth/refresh".equals(path) && "POST".equals(request.getMethod())) {
                refreshCalls.incrementAndGet();
                com.bethanysbakery.admin.core.network.RefreshRequest req =
                        GSON.fromJson(request.getBody().string(java.nio.charset.StandardCharsets.UTF_8),
                                com.bethanysbakery.admin.core.network.RefreshRequest.class);
                if ("refresh".equals(req.refreshToken)) {
                    return b.code(200).addHeader("Content-Type", "application/json")
                            .body(GSON.toJson(SESSION)).build();
                }
                return b.code(401).build();
            }
            if ("/auth/logout".equals(path) && "POST".equals(request.getMethod())) {
                return b.code(204).build();
            }
            if ("/me".equals(path) && "GET".equals(request.getMethod())) {
                return b.code(200).addHeader("Content-Type", "application/json")
                        .body("{\"id\":\"admin-1\",\"email\":\"a@example.com\",\"name\":\"Admin\"}").build();
            }
            if ("/devices".equals(path) && "GET".equals(request.getMethod())) {
                List<AdminDeviceSummary> list = new ArrayList<>();
                AdminDeviceSummary d = new AdminDeviceSummary();
                d.id = "d-1"; d.name = "Kitchen Tablet"; d.platform = "ANDROID";
                d.status = "ACTIVE"; d.pairedAt = "2026-01-01T00:00:00Z";
                list.add(d);
                return b.code(200).addHeader("Content-Type", "application/json")
                        .body(GSON.toJson(list, DEVICE_LIST_TYPE)).build();
            }
            if (path.startsWith("/devices/") && "DELETE".equals(request.getMethod())) {
                return b.code(204).build();
            }
            return b.code(404).build();
        }
    }

    private static final class FakeTokenStore implements TokenStore {
        private AdminTokens tokens;
        @Override public void save(AdminTokens tokens) { this.tokens = tokens; }
        @Override public AdminTokens load() { return tokens; }
        @Override public void clear() { tokens = null; }
    }
}
