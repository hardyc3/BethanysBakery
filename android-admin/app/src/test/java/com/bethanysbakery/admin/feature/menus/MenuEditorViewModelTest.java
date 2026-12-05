package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.os.Looper;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.time.LocalDate;
import java.util.concurrent.Executor;

import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** View model tests against a MockWebServer admin API. */
class MenuEditorViewModelTest {

    private static final Gson GSON = new GsonBuilder().create();

    @BeforeAll
    static void initMainLooper() {
        try {
            Looper.prepareMainLooper();
        } catch (RuntimeException ignored) {
            // Main looper already prepared for this test JVM thread.
        }
    }

    private MockWebServer server;
    private MenuRepository repository;
    private MenuEditorViewModel viewModel;
    private String menuId;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build();
        AdminApi api = retrofit.create(AdminApi.class);
        Executor inline = command -> command.run();
        repository = new MenuRepository(api, inline);
        viewModel = new MenuEditorViewModel(repository, inline,
                MenuEditorViewModel.UiPoster.direct());
        menuId = "m1";
        // Seed a draft menu once; consume its request so the queue is clean for each test.
        enqueue(201,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":1,"
                        + "\"createdAt\":\"2026-11-09T00:00:00Z\",\"updatedAt\":\"2026-11-09T00:00:00Z\"}");
        viewModel.createNewMenu("Weekly menu");
        server.takeRequest();
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void createNewMenuTransitionsToDraftWithId() {
        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.menu);
        assertEquals("m1", state.menu.id);
        assertEquals("Weekly menu", state.menu.title);
        assertTrue(state.menu.isDraft());
    }

    @Test
    void addBakingDaySelectsTheNewDay() throws Exception {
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
    void publishSetsMenuPublished() throws Exception {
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
        JsonObject body = JsonParser.parseString(request.getBody().utf8()).getAsJsonObject();
        assertEquals(true, body.get("notificationEnabled").getAsBoolean());
    }

    @Test
    void cancelMenuSetsCancelledAndReason() throws Exception {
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
    void previewRecipientsShowsServerAuthoritativeCount() throws Exception {
        enqueue(200,
                "{\"eventType\":\"MENU_PUBLISHED\",\"asOf\":\"2026-11-12T09:00:00Z\","
                        + "\"customerCount\":42,\"channelCounts\":{\"email\":40,\"sms\":2},"
                        + "\"items\":[],\"page\":0,\"size\":20,\"total\":42}");

        viewModel.previewRecipients();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.recipientPreview);
        assertEquals(42, state.recipientPreview.customerCount);
        assertEquals(40, state.recipientPreview.channelCounts.email);
        assertEquals(2, state.recipientPreview.channelCounts.sms);

        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications/recipient-preview", request.getTarget());
        JsonObject body = JsonParser.parseString(request.getBody().utf8()).getAsJsonObject();
        assertEquals("MENU_PUBLISHED", body.get("eventType").getAsString());
        assertEquals("MENU", body.get("entityType").getAsString());
        assertEquals("m1", body.get("entityId").getAsString());
    }

    @Test
    void publishValidationErrorIsSurfacedAndMenuStaysDraft() throws Exception {
        enqueue(409,
                "{\"type\":\"about:blank\",\"title\":\"Publish validation failed\","
                        + "\"status\":409,\"code\":\"PUBLISH_VALIDATION_FAILED\","
                        + "\"detail\":\"Missing pickup window for 2026-11-20.\"}");

        viewModel.publish();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state);
        assertNotNull(state.publishError);
        assertEquals("PUBLISH_VALIDATION_FAILED", state.publishError.getCode());
        assertEquals(409, state.publishError.getStatus());
        assertTrue(state.menu.isDraft(), "Menu must stay draft on publish failure");
    }

    private void enqueue(int code, String body) {
        okhttp3.Headers headers = okhttp3.Headers.of("Content-Type", "application/json");
        server.enqueue(new mockwebserver3.MockResponse(code, headers, body));
    }
}
