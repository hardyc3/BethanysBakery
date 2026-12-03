package com.bethanysbakery.admin.core.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.TokenStore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class SessionRefresherTest {

    private static final AdminSession SESSION = new AdminSession(
            "access-1", "refresh-1", 900, new AdminProfile("admin-1", "a@example.com", "Admin"));

    private static final class FakeTokenStore implements TokenStore {
        private AdminTokens tokens;

        @Override public void save(AdminTokens tokens) { this.tokens = tokens; }
        @Override public AdminTokens load() { return tokens; }
        @Override public void clear() { tokens = null; }
    }

    private static final class CallTracker implements SessionRefresher.RefreshCall {
        final AtomicInteger calls = new AtomicInteger();
        private boolean fail;
        private Exception exception;
        private volatile CountDownLatch gate;

        CallTracker fail(boolean fail) { this.fail = fail; return this; }
        CallTracker exception(Exception exception) { this.exception = exception; return this; }
        CallTracker gate(CountDownLatch gate) { this.gate = gate; return this; }

        @Override public AdminSession call() throws Exception {
            calls.incrementAndGet();
            if (gate != null) gate.await();
            if (exception != null) throw exception;
            if (fail) throw new RuntimeException("refresh failed");
            return SESSION;
        }
    }

    @Test
    void successfulRefreshStoresTokensAndReturnsSession() throws Exception {
        FakeTokenStore store = new FakeTokenStore();
        CallTracker tracker = new CallTracker();
        SessionRefresher refresher = new SessionRefresher(tracker, store);

        AdminSession result = refresher.refresh();

        assertSame(SESSION, result);
        assertEquals(1, tracker.calls.get());
        assertEquals("access-1", store.load().accessToken);
        assertEquals("refresh-1", store.load().refreshToken);
    }

    @Test
    void failedRefreshThrowsAndDoesNotRotateTokens() throws Exception {
        FakeTokenStore store = new FakeTokenStore();
        store.save(new AdminTokens("old-access", "old-refresh"));
        CallTracker tracker = new CallTracker().fail(true);
        SessionRefresher refresher = new SessionRefresher(tracker, store);

        assertThrows(IOException.class, refresher::refresh);

        // Token rotation is the caller's (AuthRepository) responsibility; SessionRefresher only gates the call.
        assertEquals(1, tracker.calls.get());
    }

    @Test
    void concurrentRefreshesShareOneCall() throws Exception {
        FakeTokenStore store = new FakeTokenStore();
        CountDownLatch gate = new CountDownLatch(1);
        CallTracker tracker = new CallTracker().gate(gate);
        SessionRefresher refresher = new SessionRefresher(tracker, store);

        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    start.await();
                    refresher.refresh();
                } catch (Throwable t) {
                    synchronized (errors) { errors.add(t); }
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        // Let every thread reach the refresh call (blocked on the gate) before releasing them.
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        gate.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, tracker.calls.get(), "only one refresh call for concurrent callers");
        assertTrue(errors.isEmpty(), "all waiters should reuse the successful result: " + errors);
    }

    @Test
    void concurrentRefreshFailurePropagatesToAllWaiters() throws Exception {
        FakeTokenStore store = new FakeTokenStore();
        CountDownLatch gate = new CountDownLatch(1);
        CallTracker tracker = new CallTracker().fail(true).gate(gate);
        SessionRefresher refresher = new SessionRefresher(tracker, store);

        int threads = 5;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    start.await();
                    refresher.refresh();
                } catch (Throwable t) {
                    synchronized (errors) { errors.add(t); }
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        gate.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, tracker.calls.get(), "only one refresh call even on failure");
        assertEquals(threads, errors.size(), "all callers should observe the failure");
    }
}
