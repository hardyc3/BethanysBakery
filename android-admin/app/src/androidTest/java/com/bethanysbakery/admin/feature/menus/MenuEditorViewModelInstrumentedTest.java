package com.bethanysbakery.admin.feature.menus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.time.LocalDate;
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
 * Instrumented coverage of the weekly menu editor flows against a MockWebServer admin API. Runs on
 * a device/emulator so Android LiveData main-looper behavior is exercised for real.
 */
@RunWith(AndroidJUnit4.class)
public class MenuEditorViewModelInstrumentedTest {

    private static final Gson GSON = new GsonBuilder().create();

    private MockWebServer server;
    private MenuRepository repository;
    private MenuEditorViewModel viewModel;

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
        // Direct poster keeps assertions synchronous on the instrumentation main thread.
        viewModel = new MenuEditorViewModel(repository, inline,
                MenuEditorViewModel.UiPoster.direct());
        seedDraftMenu();
    }

    @After
    public void tearDown() throws Exception {
        server.close();
    }

    @Test
    public void createNewMenuTransitionsToDraftWithId() {
        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.menu);
        assertEquals("m1", state.menu.id);
        assertTrue(state.menu.isDraft());
    }

    @Test
    public void addBakingDaySelectsTheNewDay() throws Exception {
        enqueue(201,
                "{\"id\":\"d1\",\"menuId\":\"m1\",\"bakeDate\":\"2026-11-20\",\"status\":\"DRAFT\","
                        + "\"pickupWindows\":[],\"offerings\":[],\"version\":1}");

        viewModel.addBakingDay(LocalDate.of(2026, 11, 20));

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.selectedDate);
        assertEquals("d1", state.selectedDate.id);
        assertEquals("2026-11-20", state.selectedDate.bakeDate);
        assertTrue(state.hasSelectedDate());

        RecordedRequest request = server.takeRequest();
        assertEquals("/menus/m1/dates", request.getTarget());
        assertEquals("POST", request.getMethod());
    }

    @Test
    public void publishSetsMenuPublished() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"PUBLISHED\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":2,"
                        + "\"publishedAt\":\"2026-11-09T00:00:00Z\"}");

        viewModel.publish();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertTrue(state.menu.isPublished());

        RecordedRequest request = server.takeRequest();
        assertEquals("/menus/m1/publish", request.getTarget());
    }

    @Test
    public void publishValidationErrorKeepsMenuDraft() throws Exception {
        enqueue(409,
                "{\"type\":\"about:blank\",\"title\":\"Publish validation failed\","
                        + "\"status\":409,\"code\":\"PUBLISH_VALIDATION_FAILED\","
                        + "\"detail\":\"Missing pickup window for 2026-11-20.\"}");

        viewModel.publish();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.publishError);
        assertEquals("PUBLISH_VALIDATION_FAILED", state.publishError.getCode());
        assertTrue(state.menu.isDraft());
    }

    @Test
    public void cancelMenuSetsCancelledAndReason() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"CANCELLED\","
                        + "\"notificationEnabled\":true,\"cancellationReason\":\"Too much dough\","
                        + "\"dates\":[],\"version\":2}");

        viewModel.cancelMenu("Too much dough");

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertTrue(state.menu.isCancelled());
        assertEquals("Too much dough", state.menu.cancellationReason);

        RecordedRequest request = server.takeRequest();
        assertEquals("/menus/m1/cancel", request.getTarget());
    }

    @Test
    public void previewRecipientsShowsServerAuthoritativeCount() throws Exception {
        enqueue(200,
                "{\"eventType\":\"MENU_PUBLISHED\",\"asOf\":\"2026-11-12T09:00:00Z\","
                        + "\"customerCount\":42,\"channelCounts\":{\"email\":40,\"sms\":2},"
                        + "\"items\":[],\"page\":0,\"size\":20,\"total\":42}");

        viewModel.previewRecipients();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.recipientPreview);
        assertEquals(42, state.recipientPreview.customerCount.intValue());
        assertEquals(40, state.recipientPreview.channelCounts.email.intValue());
        assertEquals(2, state.recipientPreview.channelCounts.sms.intValue());

        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications/recipient-preview?page=0&size=20", request.getTarget());
    }

    /* ---------- helpers ---------- */

    private void seedDraftMenu() throws Exception {
        enqueue(201,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":1,"
                        + "\"createdAt\":\"2026-11-09T00:00:00Z\",\"updatedAt\":\"2026-11-09T00:00:00Z\"}");
        viewModel.createNewMenu("Weekly menu");
        server.takeRequest();
        android.os.Handler main = new android.os.Handler(
                android.os.Looper.getMainLooper());
        final java.util.concurrent.CountDownLatch latch =
                new java.util.concurrent.CountDownLatch(1);
        main.post(new Runnable() {
            @Override public void run() {
                latch.countDown();
            }
        });
        try {
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private void enqueue(int code, String body) {
        Headers headers = Headers.of("Content-Type", "application/json");
        server.enqueue(new MockResponse(code, headers, body));
    }

    public static final class Stub {
        private Stub() {
        }
    }
}
