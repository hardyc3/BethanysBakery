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

/** Queue filters, lazy paging, and retry state against a MockWebServer admin API. */
class NotificationQueueViewModelTest {
    private MockWebServer server;
    private NotificationQueueViewModel viewModel;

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
        viewModel = new NotificationQueueViewModel(repository, inline,
                NotificationQueueViewModel.UiPoster.direct());
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void defaultLoadRequestsFailedFilterAndExposesRetryRows() throws Exception {
        enqueueList(1, item("n1", "FAILED", 3, "smtp 550", "j***@example.com"));

        viewModel.load();

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertEquals(NotificationQueueViewModel.Filter.FAILED, state.filter);
        assertEquals(1, state.items.size());
        assertEquals("FAILED", state.items.get(0).status);
        assertEquals(3, state.items.get(0).attempts);
        assertFalse(state.loading);
        assertTrue(state.hasMore() == false);

        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications?status=FAILED&page=0&size=50", request.getTarget());
    }

    @Test
    void changingFilterClearsExistingRowsAndRequestsNewStatus() throws Exception {
        enqueueList(0);
        viewModel.load();
        server.takeRequest();
        enqueueList(1, item("n2", "SENT", 1, null, null));

        viewModel.setFilter(NotificationQueueViewModel.Filter.SENT);

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertEquals(NotificationQueueViewModel.Filter.SENT, state.filter);
        assertEquals("SENT", state.items.get(0).status);
        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications?status=SENT&page=0&size=50", request.getTarget());
    }

    @Test
    void loadMoreAppendsNextPageAndKeepsTotal() throws Exception {
        enqueueList(2, item("n1", "FAILED", 1, null, null));
        viewModel.load();
        server.takeRequest();
        enqueueList(2, item("n2", "FAILED", 1, null, null));

        viewModel.loadMore();

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertEquals(2, state.items.size());
        assertEquals(2, state.total);
        assertEquals(1, state.page);
        RecordedRequest request = server.takeRequest();
        assertEquals("/notifications?status=FAILED&page=1&size=50", request.getTarget());
    }

    @Test
    void loadMoreWithoutMorePagesDoesNotHitServer() throws Exception {
        enqueueList(1, item("n1", "FAILED", 1, null, null));
        viewModel.load();
        server.takeRequest();

        viewModel.loadMore();

        assertEquals(1, server.getRequestCount());
    }

    @Test
    void retrySuccessRequeuesAndRefreshesFirstPage() throws Exception {
        enqueueList(1, item("n1", "FAILED", 2, null, null));
        viewModel.load();
        server.takeRequest();
        enqueue(200, "{\"id\":\"n1\",\"recipientType\":\"CUSTOMER\","
                + "\"eventType\":\"ORDER_READY\",\"status\":\"QUEUED\",\"attempts\":0,"
                + "\"deliveries\":[]}");
        enqueueList(0);

        viewModel.retry("n1");

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertFalse(state.retrying);
        assertEquals("Notification requeued. Queue refreshed.", state.message);
        assertEquals(0, state.items.size());

        RecordedRequest retry = server.takeRequest();
        assertEquals("POST", retry.getMethod());
        assertEquals("/notifications/n1/retry", retry.getTarget());
        RecordedRequest refresh = server.takeRequest();
        assertEquals("/notifications?status=FAILED&page=0&size=50", refresh.getTarget());
    }

    @Test
    void retryConflictShowsNotRetryableAndReloadsQueue() throws Exception {
        enqueueList(1, item("n1", "FAILED", 2, null, null));
        viewModel.load();
        server.takeRequest();
        enqueue(409, "{\"type\":\"about:blank\",\"title\":\"Conflict\",\"status\":409,"
                + "\"code\":\"NOT_RETRYABLE\",\"detail\":\"Notification is not retryable\"}");
        enqueueList(1, item("n1", "SENT", 2, null, null));

        viewModel.retry("n1");

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertNotNull(state.error);
        assertEquals(409, state.error.getStatus());
        assertEquals("Notification is no longer retryable. Queue refreshed.", state.message);
        assertEquals("SENT", state.items.get(0).status);

        server.takeRequest();
        RecordedRequest refresh = server.takeRequest();
        assertEquals("/notifications?status=FAILED&page=0&size=50", refresh.getTarget());
    }

    @Test
    void listFailureKeepsFilterAndSurfacesError() throws Exception {
        enqueue(500, "{\"type\":\"about:blank\",\"title\":\"Server error\",\"status\":500,"
                + "\"detail\":\"Queue unavailable\"}");

        viewModel.load();

        NotificationQueueViewModel.QueueState state = viewModel.getLastState();
        assertNotNull(state.error);
        assertEquals(500, state.error.getStatus());
        assertEquals("Queue unavailable", state.error.getDetail());
        assertFalse(state.loading);
    }

    private static NotificationModels.NotificationItem item(String id, String status, int attempts,
                                                             String lastError, String masked) {
        NotificationModels.NotificationItem item = new NotificationModels.NotificationItem();
        item.id = id;
        item.recipientType = "CUSTOMER";
        item.eventType = "MENU_PUBLISHED";
        item.entityType = "MENU";
        item.entityId = "m1";
        item.status = status;
        item.attempts = attempts;
        item.lastError = lastError;
        if (masked != null) {
            NotificationModels.NotificationDelivery delivery =
                    new NotificationModels.NotificationDelivery();
            delivery.channel = "EMAIL";
            delivery.destinationMasked = masked;
            delivery.status = status;
            delivery.attempts = attempts;
            delivery.lastError = lastError;
            item.deliveries = java.util.Collections.singletonList(delivery);
        }
        return item;
    }

    private void enqueueList(long total, NotificationModels.NotificationItem... items) {
        StringBuilder body = new StringBuilder("{\"items\":[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) body.append(',');
            NotificationModels.NotificationItem item = items[i];
            body.append("{\"id\":\"").append(item.id)
                    .append("\",\"recipientType\":\"").append(item.recipientType)
                    .append("\",\"eventType\":\"").append(item.eventType)
                    .append("\",\"entityType\":\"").append(item.entityType)
                    .append("\",\"entityId\":\"").append(item.entityId)
                    .append("\",\"status\":\"").append(item.status)
                    .append("\",\"attempts\":").append(item.attempts);
            if (item.lastError != null) {
                body.append(",\"lastError\":\"").append(item.lastError).append('"');
            }
            body.append(",\"deliveries\":[");
            if (item.deliveries != null) {
                for (int d = 0; d < item.deliveries.size(); d++) {
                    NotificationModels.NotificationDelivery delivery = item.deliveries.get(d);
                    if (d > 0) body.append(',');
                    body.append("{\"channel\":\"").append(delivery.channel)
                            .append("\",\"destinationMasked\":\"")
                            .append(delivery.destinationMasked)
                            .append("\",\"status\":\"").append(delivery.status)
                            .append("\",\"attempts\":").append(delivery.attempts)
                            .append('}');
                }
            }
            body.append("]}");
        }
        body.append("],\"total\":").append(total).append('}');
        enqueue(200, body.toString());
    }

    private void enqueue(int code, String body) {
        server.enqueue(new MockResponse.Builder()
                .code(code)
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build());
    }
}
