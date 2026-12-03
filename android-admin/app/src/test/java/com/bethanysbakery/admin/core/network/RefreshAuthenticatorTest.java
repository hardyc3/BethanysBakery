package com.bethanysbakery.admin.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.RefreshAuthenticator.RefreshExecutor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import mockwebserver3.Dispatcher;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.OkHttpClient;
import okhttp3.Request;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RefreshAuthenticatorTest {

    private static final AdminSession SESSION = new AdminSession(
            "access-1", "refresh-1", 900, new AdminProfile("admin-1", "a@example.com", "Admin"));

    private MockWebServer server;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                if ("Bearer access-1".equals(request.getHeaders().get("Authorization"))) {
                    return new MockResponse.Builder().code(200).body("ok").build();
                }
                return new MockResponse.Builder().code(401).body("unauthorized").build();
            }
        });
        server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    private OkHttpClient client(AtomicInteger calls) {
        RefreshExecutor refresh = () -> {
            calls.incrementAndGet();
            return SESSION;
        };
        return new OkHttpClient.Builder()
                .authenticator(new RefreshAuthenticator(
                        refresh, () -> "access-1", () -> { }))
                .build();
    }

    @Test
    void expiredTokenIsRefreshedOnceAndRequestSucceeds() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        OkHttpClient client = client(calls);
        okhttp3.Response response = client.newCall(new Request.Builder().url(server.url("/")).build()).execute();
        assertEquals(200, response.code());
        response.close();
        assertEquals(1, calls.get(), "exactly one refresh for one expired access token");
    }

    @Test
    void concurrent401sShareOneRefreshCall() throws Exception {
        int threads = 10;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Throwable> errors = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        OkHttpClient client = new OkHttpClient.Builder()
                .authenticator(new RefreshAuthenticator(
                        () -> {
                            calls.incrementAndGet();
                            if (gate != null) gate.await();
                            return SESSION;
                        },
                        () -> "access-1", () -> { }))
                .build();
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    start.await();
                    okhttp3.Response response = client.newCall(
                            new Request.Builder().url(server.url("/")).build()).execute();
                    if (response.code() != 200) {
                        synchronized (errors) { errors.add(new IOException("HTTP " + response.code())); }
                    } else {
                        response.close();
                    }
                } catch (Throwable t) {
                    synchronized (errors) { errors.add(t); }
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        // Let every thread reach the authenticator (blocked on the gate) before releasing them.
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        gate.countDown();
        assertTrue(done.await(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, calls.get(), "only one refresh call for concurrent 401s");
        assertTrue(errors.isEmpty(), "all retries should succeed: " + errors);
    }
}
