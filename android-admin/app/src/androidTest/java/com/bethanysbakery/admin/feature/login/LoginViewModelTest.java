package com.bethanysbakery.admin.feature.login;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.network.AdminLoginRequest;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LoginViewModelTest {
    private static final Gson GSON = new Gson();
    private static final AdminSession SESSION = new AdminSession(
            "access-1", "refresh-1", 900, new AdminProfile("admin-1", "a@example.com", "Admin"));

    private MockWebServer server;
    private AuthRepository repository;
    private TokenStore tokenStore;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.setDispatcher(new Dispatcher());
        server.start();
        tokenStore = new MemoryTokenStore();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build();
        repository = new AuthRepository(retrofit.create(AdminApi.class), tokenStore);
    }

    @After
    public void tearDown() throws Exception {
        server.close();
        tokenStore.clear();
    }

    @Test
    public void loginSuccessStoresTokens() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .addHeader("Content-Type", "application/json")
                .body(GSON.toJson(SESSION)).build());

        AtomicReference<ApiCallResult<AdminSession>> resultRef = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        AdminLoginRequest request = new AdminLoginRequest("a@example.com", "password", "123456", null, null);
        new Thread(() -> {
            resultRef.set(repository.login(request));
            latch.countDown();
        }).start();
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        ApiCallResult<AdminSession> result = resultRef.get();
        assertTrue(result instanceof ApiCallResult.Success);
        assertNotNull(tokenStore.load());
        assertEquals("access-1", tokenStore.load().accessToken);
    }

    @Test
    public void invalidPasswordReturnsGenericFailureWithoutStoringTokens() throws Exception {
        server.enqueue(new MockResponse.Builder().code(401)
                .addHeader("Content-Type", "application/problem+json")
                .body("{\"title\":\"Unauthorized\",\"status\":401,\"code\":\"INVALID_CREDENTIALS\"}").build());

        AtomicReference<ApiCallResult<AdminSession>> resultRef = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        AdminLoginRequest request = new AdminLoginRequest("a@example.com", "wrong", null, null, null);
        new Thread(() -> {
            resultRef.set(repository.login(request));
            latch.countDown();
        }).start();
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        ApiCallResult<AdminSession> result = resultRef.get();
        assertTrue(result instanceof ApiCallResult.Failure);
        ApiError error = ((ApiCallResult.Failure<AdminSession>) result).getError();
        assertEquals("INVALID_CREDENTIALS", error.getCode());
        assertNull(tokenStore.load());
    }

    private static final class MemoryTokenStore implements TokenStore {
        private AdminTokens tokens;
        @Override public void save(AdminTokens tokens) { this.tokens = tokens; }
        @Override public AdminTokens load() { return tokens; }
        @Override public void clear() { tokens = null; }
    }

    private static final class Dispatcher extends mockwebserver3.Dispatcher {
        @Override
        public mockwebserver3.MockResponse dispatch(RecordedRequest request) {
            if ("/auth/login".equals(request.getUrl().encodedPath()) && "POST".equals(request.getMethod())) {
                AdminLoginRequest req = GSON.fromJson(
                        request.getBody().string(StandardCharsets.UTF_8), AdminLoginRequest.class);
                if ("a@example.com".equals(req.email) && "password".equals(req.password)) {
                    return new MockResponse.Builder().code(200)
                            .addHeader("Content-Type", "application/json")
                            .body(GSON.toJson(SESSION)).build();
                }
                return new MockResponse.Builder().code(401)
                        .addHeader("Content-Type", "application/problem+json")
                        .body("{\"code\":\"INVALID_CREDENTIALS\"}").build();
            }
            return new MockResponse.Builder().code(404).build();
        }
    }
}
