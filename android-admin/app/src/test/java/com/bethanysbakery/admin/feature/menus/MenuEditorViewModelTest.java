package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.os.Looper;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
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
    void publishedMenuCannotAddBakingDay() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"PUBLISHED\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":2}");
        viewModel.loadMenu(menuId);
        server.takeRequest();
        int requestCount = server.getRequestCount();

        viewModel.addBakingDay(LocalDate.of(2026, 11, 20));

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertTrue(state.isPublished());
        assertEquals(requestCount, server.getRequestCount());
    }

    @Test
    void loadMenuUsesServerNotificationSettings() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                        + "\"notificationEnabled\":false,\"notifyAt\":\"2026-11-20T08:00:00Z\","
                        + "\"dates\":[],\"version\":2}");

        viewModel.loadMenu(menuId);

        assertFalse(viewModel.isNotificationEnabled());
        assertEquals("2026-11-20T08:00:00Z", viewModel.getNotifyAt());
        RecordedRequest request = server.takeRequest();
        assertEquals("/menus/m1", request.getTarget());
    }

    @Test
    void loadMenuDefaultsNotificationSettingsWhenOmitted() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                        + "\"dates\":[],\"version\":2}");

        viewModel.loadMenu(menuId);

        assertTrue(viewModel.isNotificationEnabled());
        assertNull(viewModel.getNotifyAt());
        server.takeRequest();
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
    void publishedMenuCannotBeSavedAsDraft() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"PUBLISHED\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":2}");
        viewModel.loadMenu(menuId);
        server.takeRequest();
        int requestCount = server.getRequestCount();

        viewModel.saveDraft();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertTrue(state.isPublished());
        assertFalse(state.saving);
        assertEquals(null, state.error);
        assertEquals(null, state.saveError);
        assertEquals(requestCount, server.getRequestCount());
    }

    @Test
    void publishedMenuRejectsPickupWindowMutations() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"PUBLISHED\","
                        + "\"notificationEnabled\":true,\"dates\":[{\"id\":\"d1\","
                        + "\"menuId\":\"m1\",\"bakeDate\":\"2026-11-20\",\"status\":\"PUBLISHED\","
                        + "\"pickupWindows\":[{\"id\":\"w1\",\"menuDateId\":\"d1\","
                        + "\"label\":\"9:00 AM - 10:00 AM\","
                        + "\"startAt\":\"2026-11-20T16:00:00Z\","
                        + "\"endAt\":\"2026-11-20T17:00:00Z\",\"maxOrders\":10,"
                        + "\"reservedOrders\":0,\"availableCapacity\":10,"
                        + "\"status\":\"ACTIVE\"}],\"offerings\":[],\"version\":1}],\"version\":2}");
        viewModel.loadMenu(menuId);
        server.takeRequest();
        int requestCount = server.getRequestCount();

        viewModel.addPickupWindow(new PickupWindowWrite(
                null, "2026-11-20T10:00:00-07:00", "2026-11-20T11:00:00-07:00", 10));
        viewModel.updatePickupWindow("w1", new PickupWindowWrite(
                null, "2026-11-20T10:00:00-07:00", "2026-11-20T11:00:00-07:00", 10));
        viewModel.removePickupWindow("w1");
        viewModel.savePickupWindows(Collections.singletonList(new PickupWindowWrite(
                null, "2026-11-20T10:00:00-07:00", "2026-11-20T11:00:00-07:00", 10)));

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertTrue(state.isPublished());
        assertFalse(state.saving);
        assertEquals(null, state.error);
        assertEquals(null, state.saveError);
        assertEquals(requestCount, server.getRequestCount());
    }

    @Test
    void publishedMenuCannotBePublishedAgain() throws Exception {
        enqueue(200,
                "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"PUBLISHED\","
                        + "\"notificationEnabled\":true,\"dates\":[],\"version\":2}");
        viewModel.loadMenu(menuId);
        server.takeRequest();
        int requestCount = server.getRequestCount();

        viewModel.publish();

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertTrue(state.isPublished());
        assertFalse(state.publishing);
        assertEquals(requestCount, server.getRequestCount());
    }

    @Test
    void savePickupWindowsUpdatesExistingAndDeletesExcess() throws Exception {
        enqueue(200, draftMenuWithWindows());
        viewModel.loadMenu(menuId);
        server.takeRequest();
        enqueue(200,
                "{\"id\":\"w1\",\"menuDateId\":\"d1\",\"label\":\"9:00 AM - 10:00 AM\","
                        + "\"startAt\":\"2026-11-20T16:00:00Z\","
                        + "\"endAt\":\"2026-11-20T17:00:00Z\",\"maxOrders\":10,"
                        + "\"reservedOrders\":0,\"availableCapacity\":10,"
                        + "\"orderCutoffAt\":\"2026-11-20T04:00:00Z\",\"status\":\"ACTIVE\"}");
        enqueue(204, "");

        viewModel.savePickupWindows(Collections.singletonList(new PickupWindowWrite(
                "9:00 AM - 10:00 AM", "2026-11-20T16:00:00Z",
                "2026-11-20T17:00:00Z", 10)));

        RecordedRequest update = server.takeRequest();
        assertEquals("/pickup-windows/w1", update.getTarget());
        assertEquals("PUT", update.getMethod());
        JsonObject body = JsonParser.parseString(update.getBody().utf8()).getAsJsonObject();
        assertFalse(body.has("orderCutoffAt"));

        RecordedRequest delete = server.takeRequest();
        assertEquals("/pickup-windows/w2", delete.getTarget());
        assertEquals("DELETE", delete.getMethod());

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertEquals(1, state.selectedDate.pickupWindows.size());
        assertEquals(10, state.selectedDate.pickupWindows.get(0).maxOrders);
    }

    @Test
    void savePickupWindowsDoesNotDuplicateUnchangedWindows() throws Exception {
        enqueue(200, draftMenuWithWindows());
        viewModel.loadMenu(menuId);
        server.takeRequest();
        int requestCount = server.getRequestCount();

        viewModel.savePickupWindows(Arrays.asList(
                new PickupWindowWrite("9:00 AM - 9:30 AM", "2026-11-20T16:00:00Z",
                        "2026-11-20T16:30:00Z", 6),
                new PickupWindowWrite("9:30 AM - 10:00 AM", "2026-11-20T16:30:00Z",
                        "2026-11-20T17:00:00Z", 6)));

        assertEquals(requestCount, server.getRequestCount());
        assertEquals(2, viewModel.getLastState().selectedDate.pickupWindows.size());
    }

    @Test
    void savePickupWindowsCreatesAddedSlots() throws Exception {
        enqueue(200, draftMenuWithWindows());
        viewModel.loadMenu(menuId);
        server.takeRequest();
        enqueue(201,
                "{\"id\":\"w3\",\"menuDateId\":\"d1\",\"label\":\"10:00 AM - 10:30 AM\","
                        + "\"startAt\":\"2026-11-20T17:00:00Z\","
                        + "\"endAt\":\"2026-11-20T17:30:00Z\",\"maxOrders\":6,"
                        + "\"reservedOrders\":0,\"availableCapacity\":6,\"status\":\"ACTIVE\"}");

        viewModel.savePickupWindows(Arrays.asList(
                new PickupWindowWrite("9:00 AM - 9:30 AM", "2026-11-20T16:00:00Z",
                        "2026-11-20T16:30:00Z", 6),
                new PickupWindowWrite("9:30 AM - 10:00 AM", "2026-11-20T16:30:00Z",
                        "2026-11-20T17:00:00Z", 6),
                new PickupWindowWrite("10:00 AM - 10:30 AM", "2026-11-20T17:00:00Z",
                        "2026-11-20T17:30:00Z", 6)));

        RecordedRequest create = server.takeRequest();
        assertEquals("/menu-dates/d1/pickup-windows", create.getTarget());
        assertEquals("POST", create.getMethod());
        JsonObject body = JsonParser.parseString(create.getBody().utf8()).getAsJsonObject();
        assertFalse(body.has("orderCutoffAt"));
        assertEquals(3, viewModel.getLastState().selectedDate.pickupWindows.size());
    }

    @Test
    void createUpdateAndCancelOfferingUseAdminContract() throws Exception {
        enqueue(200, draftMenuWithOfferings());
        viewModel.loadMenu(menuId);
        server.takeRequest();

        OfferingWrite write = new OfferingWrite("t1", "Sourdough", "Daily loaf", null,
                "Flour", Collections.singletonList("WHEAT"), 650, 24, 4,
                Collections.singletonList("w1"), Collections.emptyList());
        enqueue(201, offeringJson("o1", 650, 24, 0, 24));
        viewModel.createOffering(write);

        RecordedRequest create = server.takeRequest();
        assertEquals("/menu-dates/d1/offerings", create.getTarget());
        assertEquals("POST", create.getMethod());
        JsonObject createBody = JsonParser.parseString(create.getBody().utf8()).getAsJsonObject();
        assertEquals(650, createBody.get("priceCents").getAsInt());
        assertEquals(24, createBody.get("quantityLimit").getAsInt());
        assertFalse(createBody.has("reservedCount"));
        assertEquals(1, viewModel.getLastState().selectedDate.offerings.size());

        enqueue(200, offeringJson("o1", 700, 20, 18, 2));
        viewModel.updateOffering("o1", new OfferingWrite("t1", "Sourdough", "Daily loaf", null,
                "Flour", Collections.singletonList("WHEAT"), 700, 20, 4,
                Collections.singletonList("w1"), Collections.emptyList()));

        RecordedRequest update = server.takeRequest();
        assertEquals("/offerings/o1", update.getTarget());
        assertEquals("PUT", update.getMethod());
        assertEquals(2, viewModel.getLastState().selectedDate.offerings
                .get(0).availableQuantity());

        enqueue(204, "");
        viewModel.cancelOffering("o1");
        RecordedRequest cancel = server.takeRequest();
        assertEquals("/offerings/o1", cancel.getTarget());
        assertEquals("DELETE", cancel.getMethod());
        assertEquals(0, viewModel.getLastState().selectedDate.offerings.size());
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
    void cancelSelectedDateAllowsOptionalReason() throws Exception {
        enqueue(201,
                "{\"id\":\"d1\",\"menuId\":\"m1\",\"bakeDate\":\"2026-11-20\",\"status\":\"DRAFT\","
                        + "\"pickupWindows\":[],\"offerings\":[],\"version\":1}");
        viewModel.addBakingDay(LocalDate.of(2026, 11, 20));
        server.takeRequest();

        enqueue(200,
                "{\"id\":\"d1\",\"menuId\":\"m1\",\"bakeDate\":\"2026-11-20\","
                        + "\"status\":\"CANCELLED\",\"pickupWindows\":[],\"offerings\":[],\"version\":2}");

        viewModel.cancelSelectedDate(null);

        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        assertNotNull(state.selectedDate);
        assertTrue(state.selectedDate.isCancelled());

        RecordedRequest request = server.takeRequest();
        assertEquals("/menu-dates/d1/cancel", request.getTarget());
        JsonObject body = JsonParser.parseString(request.getBody().utf8()).getAsJsonObject();
        assertTrue(body.isJsonObject());
        assertFalse(body.has("reason") && !body.get("reason").isJsonNull());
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

    private String draftMenuWithWindows() {
        return "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                + "\"notificationEnabled\":true,\"dates\":[{\"id\":\"d1\",\"menuId\":\"m1\","
                + "\"bakeDate\":\"2026-11-20\",\"status\":\"DRAFT\",\"pickupWindows\":["
                + "{\"id\":\"w1\",\"menuDateId\":\"d1\",\"label\":\"9:00 AM - 9:30 AM\","
                + "\"startAt\":\"2026-11-20T16:00:00Z\","
                + "\"endAt\":\"2026-11-20T16:30:00Z\",\"maxOrders\":6,"
                + "\"reservedOrders\":0,\"availableCapacity\":6,\"status\":\"ACTIVE\"},"
                + "{\"id\":\"w2\",\"menuDateId\":\"d1\",\"label\":\"9:30 AM - 10:00 AM\","
                + "\"startAt\":\"2026-11-20T16:30:00Z\","
                + "\"endAt\":\"2026-11-20T17:00:00Z\",\"maxOrders\":6,"
                + "\"reservedOrders\":0,\"availableCapacity\":6,\"status\":\"ACTIVE\"}],"
                + "\"offerings\":[],\"version\":1}],\"version\":2}";
    }

    private String draftMenuWithOfferings() {
        return "{\"id\":\"m1\",\"title\":\"Weekly menu\",\"status\":\"DRAFT\","
                + "\"notificationEnabled\":true,\"dates\":[{\"id\":\"d1\",\"menuId\":\"m1\","
                + "\"bakeDate\":\"2026-11-20\",\"status\":\"DRAFT\",\"pickupWindows\":["
                + "{\"id\":\"w1\",\"menuDateId\":\"d1\",\"label\":\"9:00 AM - 9:30 AM\","
                + "\"startAt\":\"2026-11-20T16:00:00Z\","
                + "\"endAt\":\"2026-11-20T16:30:00Z\",\"maxOrders\":6,"
                + "\"reservedOrders\":0,\"availableCapacity\":6,\"status\":\"ACTIVE\"}],"
                + "\"offerings\":[],\"version\":1}],\"version\":2}";
    }

    private String offeringJson(String id, int priceCents, int quantityLimit,
                                int reservedCount, int availableQuantity) {
        return "{\"id\":\"" + id + "\",\"menuDateId\":\"d1\",\"itemTemplateId\":\"t1\","
                + "\"name\":\"Sourdough\",\"description\":\"Daily loaf\","
                + "\"ingredientsText\":\"Flour\",\"allergenTags\":[\"WHEAT\"],"
                + "\"priceCents\":" + priceCents + ",\"quantityLimit\":" + quantityLimit + ","
                + "\"reservedCount\":" + reservedCount + ","
                + "\"availableQuantity\":" + availableQuantity + ","
                + "\"status\":\"ACTIVE\",\"windowIds\":[\"w1\"],"
                + "\"customizationGroups\":[],\"version\":1}";
    }
}
