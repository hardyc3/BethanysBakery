package com.bethanysbakery.admin.feature.menus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.network.AdminApi;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.List;
import java.util.concurrent.Executor;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.Headers;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented coverage of the Menus tab list against a MockWebServer admin API.
 */
@RunWith(AndroidJUnit4.class)
public class MenusViewModelInstrumentedTest {

    private static final Gson GSON = new GsonBuilder().create();

    private MockWebServer server;
    private MenuRepository repository;
    private MenusViewModel viewModel;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build();
        AdminApi api = retrofit.create(AdminApi.class);
        Executor inline = command -> command.run();
        repository = new MenuRepository(api, inline);
        viewModel = new MenusViewModel(repository, inline,
                MenusViewModel.UiPoster.direct());
    }

    @After
    public void tearDown() throws Exception {
        server.close();
    }

    @Test
    public void listMenusReturnsDraftsByDefault() throws Exception {
        enqueue(200,
                "[{\"id\":\"m1\",\"title\":\"November menu\",\"status\":\"DRAFT\","
                        + "\"firstBakeDate\":\"2026-11-20\",\"dates\":[\"2026-11-20\"],"
                        + "\"updatedAt\":\"2026-11-09T00:00:00Z\"}]");

        viewModel.setFilter(MenuStatus.DRAFT);

        MenusViewModel.UiState state = viewModel.getLastState();
        assertNotNull(state);
        assertEquals(1, state.menus.size());
        assertEquals("m1", state.menus.get(0).id);
        assertEquals(MenuStatus.DRAFT, state.menus.get(0).status);

        RecordedRequest request = server.takeRequest();
        assertEquals("/menus?status=DRAFT", request.getTarget());
    }

    @Test
    public void listMenuNetworkFailureSurfacesError() throws Exception {
        enqueue(500, "{\"title\":\"Internal error\",\"status\":500,\"code\":\"INTERNAL_ERROR\"}");

        viewModel.setFilter(MenuStatus.PUBLISHED);

        MenusViewModel.UiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.error);
        assertEquals("INTERNAL_ERROR", state.error.getCode());
        RecordedRequest request = server.takeRequest();
        assertEquals("/menus?status=PUBLISHED", request.getTarget());
    }

    /* ---------- helpers ---------- */

    private void enqueue(int code, String body) {
        Headers headers = Headers.of("Content-Type", "application/json");
        server.enqueue(new MockResponse(code, headers, body));
    }

    public static final class Stub {
        private Stub() {
        }
    }
}
