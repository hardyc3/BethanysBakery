package com.bethanysbakery.admin.feature.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** MockWebServer coverage of the admin notification queue, preview, reminder, and retry calls. */
class NotificationRepositoryTest {
    private MockWebServer server;
    private NotificationRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create(new Gson()))
                .build();
        repository = new NotificationRepository(retrofit.create(AdminApi.class));
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void listNotificationsSendsStatusAndPagingAndParsesMaskedDeliveries() throws Exception {
        enqueue(200, "{\"items\":[{\"id\":\"n1\",\"recipientType\":\"CUSTOMER\","
                + "\"eventType\":\"MENU_PUBLISHED\",\"entityType\":\"MENU\",\"entityId\":\"m1\","
                + "\"status\":\"FAILED\",\"createdAt\":\"2026-12-01T12:00:00Z\","
                + "\"scheduledAt\":\"2026-12-01T12:00:00Z\",\"attempts\":3,"
                + "\"lastError\":\"Provider rejected j***@example.com\","
                + "\"deliveries\":[{\"channel\":\"EMAIL\","
                + "\"destinationMasked\":\"j***@example.com\",\"status\":\"FAILED\","
                + "\"attempts\":3,\"lastError\":\"smtp 550\"}]}],\"total\":1}");

        ApiCallResult<NotificationModels.NotificationList> result =
                repository.list("FAILED", 0, 50);

        assertInstanceOf(ApiCallResult.Success.class, result);
        NotificationModels.NotificationList list =
                ((ApiCallResult.Success<NotificationModels.NotificationList>) result).getValue();
        assertNotNull(list);
        assertEquals(1, list.total);
        assertEquals("FAILED", list.items.get(0).status);
        assertEquals("j***@example.com", list.items.get(0).deliveries.get(0).destinationMasked);

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/notifications?status=FAILED&page=0&size=50", request.getTarget());
    }

    @Test
    void retryPostsToNotificationAndReturnsRequeuedState() throws Exception {
        enqueue(200, "{\"id\":\"n1\",\"recipientType\":\"CUSTOMER\","
                + "\"eventType\":\"ORDER_READY\",\"status\":\"QUEUED\",\"attempts\":0,"
                + "\"deliveries\":[]}");

        ApiCallResult<NotificationModels.NotificationItem> result = repository.retry("n1");

        assertInstanceOf(ApiCallResult.Success.class, result);
        assertEquals("QUEUED",
                ((ApiCallResult.Success<NotificationModels.NotificationItem>) result)
                        .getValue().status);
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/notifications/n1/retry", request.getTarget());
    }

    @Test
    void retryConflictSurfacesNotRetryable() throws Exception {
        enqueue(409, "{\"type\":\"about:blank\",\"title\":\"Conflict\",\"status\":409,"
                + "\"code\":\"NOT_RETRYABLE\",\"detail\":\"Notification is not retryable\"}");

        ApiCallResult<NotificationModels.NotificationItem> result = repository.retry("n1");

        assertInstanceOf(ApiCallResult.Failure.class, result);
        assertEquals("NOT_RETRYABLE",
                ((ApiCallResult.Failure<NotificationModels.NotificationItem>) result)
                        .getError().getCode());
    }

    @Test
    void pagedPreviewSendsEntityIdentityAndQueryAndParsesChannelCounts() throws Exception {
        enqueue(200, "{\"eventType\":\"ORDER_REMINDER\",\"asOf\":\"2026-12-01T12:00:00Z\","
                + "\"customerCount\":3,\"channelCounts\":{\"email\":2,\"sms\":1},"
                + "\"items\":[{\"customerId\":\"c1\",\"name\":\"Jamie\","
                + "\"channels\":[\"EMAIL\"],\"emailMasked\":\"j***@example.com\","
                + "\"phoneMasked\":\"***1234\",\"reasons\":[]}],"
                + "\"page\":1,\"size\":20,\"total\":3}");

        ApiCallResult<NotificationRecipientPreview> result =
                repository.preview("ORDER_REMINDER", "MENU_DATE", "d1", 1, 20);

        NotificationRecipientPreview preview =
                ((ApiCallResult.Success<NotificationRecipientPreview>) result).getValue();
        assertEquals(3, preview.customerCount);
        assertEquals(2, preview.channelCounts.email);
        assertEquals(1, preview.channelCounts.sms);
        assertEquals("j***@example.com", preview.items.get(0).emailMasked);
        assertEquals(1, preview.page);

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/notifications/recipient-preview?page=1&size=20", request.getTarget());
        JsonObject body = JsonParser.parseString(request.getBody().utf8()).getAsJsonObject();
        assertEquals("ORDER_REMINDER", body.get("eventType").getAsString());
        assertEquals("MENU_DATE", body.get("entityType").getAsString());
        assertEquals("d1", body.get("entityId").getAsString());
    }

    @Test
    void reminderAccepts202WithEmptyBody() throws Exception {
        enqueue(202, "");

        ApiCallResult<Void> result = repository.sendReminder("d1");

        assertInstanceOf(ApiCallResult.Success.class, result);
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/menu-dates/d1/remind", request.getTarget());
        assertTrue(request.getBody().size() == 0);
    }

    private void enqueue(int code, String body) {
        server.enqueue(new MockResponse.Builder()
                .code(code)
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build());
    }
}
