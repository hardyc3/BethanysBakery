package com.bethanysbakery.admin.feature.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Executor;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Lazy paging and read-only recipient preview state against the S9 contract. */
class RecipientPreviewViewModelTest {
    private MockWebServer server;
    private RecipientPreviewViewModel viewModel;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        NotificationRepository repository =
                new NotificationRepository(retrofit.create(AdminApi.class));
        Executor inline = command -> command.run();
        viewModel = new RecipientPreviewViewModel(repository, inline,
                RecipientPreviewViewModel.UiPoster.direct());
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void firstPageRequestsEntityIdentityAndShowsCounts() throws Exception {
        enqueuePreview("ORDER_REMINDER", 3, 2, 1, 0, 3,
                item("c1", "Jamie", "j***@example.com", "***1234", "EMAIL"));

        viewModel.load("ORDER_REMINDER", "MENU_DATE", "d1");

        RecipientPreviewViewModel.PreviewState state = viewModel.getLastState();
        assertEquals("ORDER_REMINDER", state.eventType);
        assertEquals(3, state.customerCount);
        assertEquals(2, state.channelCounts.email);
        assertEquals(1, state.channelCounts.sms);
        assertEquals(1, state.items.size());
        assertEquals("j***@example.com", state.items.get(0).emailMasked);
        assertTrue(state.hasMore());

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/notifications/recipient-preview?page=0&size=20", request.getTarget());
    }

    @Test
    void loadMoreAppendsNextPageWithoutReplacingCounts() throws Exception {
        enqueuePreview("MENU_CANCELLED", 2, 1, 1, 0, 2,
                item("c1", "A", "a***@example.com", null, "EMAIL"));
        viewModel.load("MENU_CANCELLED", "MENU", "m1");
        server.takeRequest();
        enqueuePreview("MENU_CANCELLED", 2, 1, 1, 1, 2,
                item("c2", "B", null, "***5678", "SMS"));

        viewModel.loadMore();

        RecipientPreviewViewModel.PreviewState state = viewModel.getLastState();
        assertEquals(2, state.items.size());
        assertEquals(1, state.page);
        assertEquals(2, state.customerCount);
        assertFalse(state.hasMore());
        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications/recipient-preview?page=1&size=20", request.getTarget());
    }

    @Test
    void emptyPreviewShowsZeroCountsAndNoPages() throws Exception {
        enqueuePreview("ORDER_READY", 0, 0, 0, 0, 0);

        viewModel.load("ORDER_READY", "ORDER", "o1");

        RecipientPreviewViewModel.PreviewState state = viewModel.getLastState();
        assertEquals(0, state.customerCount);
        assertTrue(state.items.isEmpty());
        assertFalse(state.hasMore());
        assertFalse(state.loading);
    }

    @Test
    void errorKeepsPriorPageAndSurfacesFailure() throws Exception {
        enqueuePreview("ORDER_READY", 2, 2, 0, 0, 2,
                item("c1", "A", "a***@example.com", null, "EMAIL"));
        viewModel.load("ORDER_READY", "ORDER", "o1");
        server.takeRequest();
        enqueue(500, "{\"type\":\"about:blank\",\"title\":\"Server error\",\"status\":500,"
                + "\"detail\":\"Preview unavailable\"}");

        viewModel.loadMore();

        RecipientPreviewViewModel.PreviewState state = viewModel.getLastState();
        assertNotNull(state.error);
        assertEquals("Preview unavailable", state.error.getDetail());
        assertEquals(1, state.items.size());
        assertFalse(state.loading);
    }

    @Test
    void missingIdentityDoesNotCallServer() {
        viewModel.load(null, "ORDER", "o1");
        viewModel.loadMore();
        assertEquals(0, server.getRequestCount());
    }

    private static com.bethanysbakery.admin.feature.menus.RecipientPreviewItem item(
            String id, String name, String emailMasked, String phoneMasked, String channel) {
        return new com.bethanysbakery.admin.feature.menus.RecipientPreviewItem(
                id, name, java.util.Collections.singletonList(channel), emailMasked, phoneMasked,
                java.util.Collections.emptyList());
    }

    private void enqueuePreview(String eventType, int customerCount, int email, int sms,
                                int page, int total,
                                com.bethanysbakery.admin.feature.menus.RecipientPreviewItem... items) {
        StringBuilder body = new StringBuilder("{\"eventType\":\"").append(eventType)
                .append("\",\"asOf\":\"2026-12-01T12:00:00Z\",\"customerCount\":")
                .append(customerCount).append(",\"channelCounts\":{\"email\":")
                .append(email).append(",\"sms\":").append(sms).append("},\"items\":[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) body.append(',');
            com.bethanysbakery.admin.feature.menus.RecipientPreviewItem item = items[i];
            body.append("{\"customerId\":\"").append(item.customerId)
                    .append("\",\"name\":\"").append(item.name).append("\",\"channels\":[");
            for (int c = 0; c < item.channels.size(); c++) {
                if (c > 0) body.append(',');
                body.append('"').append(item.channels.get(c)).append('"');
            }
            body.append("],\"emailMasked\":");
            appendNullable(body, item.emailMasked);
            body.append(",\"phoneMasked\":");
            appendNullable(body, item.phoneMasked);
            body.append(",\"reasons\":[]}");
        }
        body.append("],\"page\":").append(page).append(",\"size\":20,\"total\":")
                .append(total).append('}');
        enqueue(200, body.toString());
    }

    private static void appendNullable(StringBuilder body, String value) {
        if (value == null) body.append("null");
        else body.append('"').append(value).append('"');
    }

    private void enqueue(int code, String body) {
        server.enqueue(new MockResponse.Builder()
                .code(code)
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build());
    }
}
