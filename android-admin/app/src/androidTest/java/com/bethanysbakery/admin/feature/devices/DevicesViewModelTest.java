package com.bethanysbakery.admin.feature.devices;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.lifecycle.Observer;

import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.network.AdminSession;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.core.storage.AdminTokens;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;
import com.bethanysbakery.admin.core.storage.TokenStore;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.security.EncryptedFileStore;
import com.bethanysbakery.admin.core.network.DeviceApiKeyProvider;
import com.bethanysbakery.admin.feature.pairing.UnpairUseCase;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
public class DevicesViewModelTest {
    private static final Gson GSON = new Gson();

    private MockWebServer server;
    private AuthRepository repository;
    private TokenStore tokenStore;
    private DevicesViewModel viewModel;
    private ExecutorService background;
    private Observer<DevicesViewModel.DevicesUiState> observer;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.setDispatcher(new Dispatcher());
        server.start();
        tokenStore = new MemoryTokenStore();
        tokenStore.save(new AdminTokens("access", "refresh"));
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EncryptedFileStore secrets = new EncryptedFileStore(context, "devices_vm_test");
        UnpairUseCase unpair = new UnpairUseCase(
                new PairedDeviceStore(context, secrets), new DeviceKeyManager(secrets), new DeviceApiKeyProvider());
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build();
        repository = new AuthRepository(retrofit.create(AdminApi.class), tokenStore);
        background = Executors.newSingleThreadExecutor();
        viewModel = new DevicesViewModel(repository, unpair, background,
                DevicesViewModel.UiPoster.main());
    }

    @After
    public void tearDown() throws Exception {
        if (observer != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> viewModel.getState().removeObserver(observer));
        }
        if (background != null) background.shutdownNow();
        server.close();
        tokenStore.clear();
    }

    @Test
    public void loadDevicesReturnsList() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<DevicesViewModel.DevicesUiState> state = new AtomicReference<>();
        observeLoadedState(latch, state);
        viewModel.loadDevices();
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        assertNotNull(state.get());
        assertEquals(1, state.get().getDevices().size());
        assertEquals("Kitchen Tablet", state.get().getDevices().get(0).name);
        assertNull(state.get().getError());
    }

    @Test
    public void revokeDeviceSucceedsAndRefreshes() throws Exception {
        CountDownLatch initialLoad = new CountDownLatch(1);
        CountDownLatch refreshedLoad = new CountDownLatch(1);
        AtomicInteger completedLoads = new AtomicInteger();
        observer = state -> {
            if (state.getPendingRevokeDeviceId() == null
                    && !state.getDevices().isEmpty()) {
                int completed = completedLoads.incrementAndGet();
                if (completed == 1) initialLoad.countDown();
                if (completed == 2) refreshedLoad.countDown();
            }
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> viewModel.getState().observeForever(observer));
        viewModel.loadDevices();
        assertTrue(initialLoad.await(5, TimeUnit.SECONDS));

        AtomicReference<DevicesViewModel.DevicesUiState> pending = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            viewModel.onRevokeClicked("d-1", false);
            pending.set(viewModel.getState().getValue());
        });
        assertEquals("d-1", pending.get().getPendingRevokeDeviceId());

        InstrumentationRegistry.getInstrumentation().runOnMainSync(viewModel::onRevokeConfirmed);
        assertTrue(refreshedLoad.await(5, TimeUnit.SECONDS));
        assertNull(viewModel.getState().getValue().getPendingRevokeDeviceId());
    }

    private void observeLoadedState(CountDownLatch latch,
                                    AtomicReference<DevicesViewModel.DevicesUiState> state) {
        observer = value -> {
            if (!value.getDevices().isEmpty() || value.getError() != null) {
                state.set(value);
                latch.countDown();
            }
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> viewModel.getState().observeForever(observer));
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
            String path = request.getUrl().encodedPath();
            if ("/devices".equals(path) && "GET".equals(request.getMethod())) {
                List<AdminDeviceSummary> list = new ArrayList<>();
                AdminDeviceSummary d = new AdminDeviceSummary();
                d.id = "d-1"; d.name = "Kitchen Tablet"; d.platform = "ANDROID";
                d.status = "ACTIVE"; d.pairedAt = "2026-01-01T00:00:00Z";
                list.add(d);
                return new MockResponse.Builder().code(200)
                        .addHeader("Content-Type", "application/json")
                        .body(GSON.toJson(list)).build();
            }
            if (path.startsWith("/devices/") && "DELETE".equals(request.getMethod())) {
                return new MockResponse.Builder().code(204).build();
            }
            return new MockResponse.Builder().code(404).build();
        }
    }
}
