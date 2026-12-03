package com.bethanysbakery.admin.core.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import com.google.gson.Gson;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionValidatorTest {

    private MockWebServer server;
    private AdminApi api;
    private FakeTokenStore tokenStore;
    private AuthRepository repository;
    private AtomicReference<Long> now = new AtomicReference<>(1_000_000_000_000L);
    private AtomicInteger meStatus = new AtomicInteger(200);

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        tokenStore = new FakeTokenStore();
        server.setDispatcher(new Dispatcher());
        server.start();
        Gson gson = new Gson();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build();
        api = retrofit.create(AdminApi.class);
        repository = new AuthRepository(api, tokenStore);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void noSessionReturnsFalse() {
        SessionValidator validator = new SessionValidator(repository, now::get);
        assertFalse(validator.validateOnResume());
    }

    @Test
    void freshSessionWithinWindowReturnsTrueWithoutMeCall() {
        tokenStore.save(new AdminTokens("access", "refresh"));
        repository.setLastMeCheck(now.get());

        SessionValidator validator = new SessionValidator(repository, now::get);
        assertTrue(validator.validateOnResume());
    }

    @Test
    void staleSessionWithSuccessfulMeUpdatesCheck() throws Exception {
        tokenStore.save(new AdminTokens("access", "refresh"));
        repository.setLastMeCheck(0L);
        meStatus.set(200);

        now.set(1_000_000_000_000L + 600_000); // 10 minutes later
        SessionValidator validator = new SessionValidator(repository, now::get);
        assertTrue(validator.validateOnResume());
        assertEquals(now.get(), repository.lastMeCheck());
    }

    @Test
    void staleSessionWithFailedMeSignsOut() throws Exception {
        tokenStore.save(new AdminTokens("access", "refresh"));
        repository.setLastMeCheck(0L);
        meStatus.set(401);

        now.set(1_000_000_000_000L + 600_000);
        SessionValidator validator = new SessionValidator(repository, now::get);
        assertFalse(validator.validateOnResume());
        assertTrue(tokenStore.load() == null);
    }

    private final class Dispatcher extends mockwebserver3.Dispatcher {
        @Override
        public mockwebserver3.MockResponse dispatch(RecordedRequest request) {
            if ("/me".equals(request.getUrl().encodedPath()) && "GET".equals(request.getMethod())) {
                return new mockwebserver3.MockResponse.Builder()
                        .code(meStatus.get())
                        .addHeader("Content-Type", "application/json")
                        .body("{\"id\":\"a\",\"email\":\"a@e.com\",\"name\":\"Admin\"}")
                        .build();
            }
            return new mockwebserver3.MockResponse.Builder().code(404).build();
        }
    }

    private static final class FakeTokenStore implements TokenStore {
        private AdminTokens tokens;
        @Override public void save(AdminTokens tokens) { this.tokens = tokens; }
        @Override public AdminTokens load() { return tokens; }
        @Override public void clear() { tokens = null; }
    }
}
