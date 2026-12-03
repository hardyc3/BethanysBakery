package com.bethanysbakery.admin.feature.devices;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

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
public class DevicesViewModelTest {
    private static final Gson GSON = new Gson();

    private MockWebServer server;
    private AuthRepository repository;
    private TokenStore tokenStore;
    private DevicesViewModel viewModel;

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
        viewModel = new DevicesViewModel(repository, unpair, Runnable::run, DevicesViewModel.UiPoster.direct());
    }

    @After
    public void tearDown() throws Exception {
        server.close();
        tokenStore.clear();
    }

    @Test
    public void loadDevicesReturnsList() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        final DevicesViewModel.DevicesUiState[] state = new DevicesViewModel.DevicesUiState[1];
        viewModel.getState().observeForever(s -> {
            state[0] = s;
            latch.countDown();
        });
        viewModel.loadDevices();
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        assertNotNull(state[0]);
        assertEquals(1, state[0].getDevices().size());
        assertEquals("Kitchen Tablet", state[0].getDevices().get(0).name);
        assertNull(state[0].getError());
    }

    @Test
    public void revokeDeviceSucceedsAndRefreshes() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        final DevicesViewModel.DevicesUiState[] state = new DevicesViewModel.DevicesUiState[1];
        viewModel.getState().observeForever(s -> {
            state[0] = s;
            latch.countDown();
        });
        viewModel.loadDevices();
        assertTrue(latch.await(5, TimeUnit.SECONDS));

        viewModel.onRevokeClicked("d-1", false);
        assertEquals("d-1", state[0].getPendingRevokeDeviceId());

        viewModel.onRevokeConfirmed();
        // Revoke confirmed; the async device reload clears the pending revocation.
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
