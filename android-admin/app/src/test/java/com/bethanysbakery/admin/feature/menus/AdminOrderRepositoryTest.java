package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.google.gson.Gson;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

class AdminOrderRepositoryTest {
    private MockWebServer server;
    private AdminOrderRepository repository;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        OkHttpClient client = new OkHttpClient.Builder()
                .callTimeout(2, TimeUnit.SECONDS)
                .build();
        AdminApi api = new Retrofit.Builder()
                .baseUrl(server.url("/admin/v1/"))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(new Gson()))
                .build()
                .create(AdminApi.class);
        repository = new AdminOrderRepository(api);
    }

    @AfterEach
    void tearDown() throws IOException {
        server.close();
    }

    @Test
    void listsOrdersWithDateAndServerPaging() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .body("{\"items\":[{\"id\":\"order-1\",\"status\":\"ACCEPTED\","
                        + "\"paymentStatus\":\"UNPAID\",\"totalCents\":2200}],\"total\":1}")
                .build());

        ApiCallResult<OrderModels.OrderList> result = repository.list("2026-11-20", 0, 200);
        assertInstanceOf(ApiCallResult.Success.class, result);
        ApiCallResult.Success<?> success = (ApiCallResult.Success<?>) result;
        OrderModels.OrderList orders = (OrderModels.OrderList) success.getValue();
        assertEquals(1, orders.total);
        assertEquals("ACCEPTED", orders.items.get(0).status);

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/admin/v1/orders?date=2026-11-20&page=0&size=200",
                request.getTarget());
    }

    @Test
    void sendsReadyTransitionAndReturnsServerConflictWithoutMutation() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .code(409)
                .body("{\"type\":\"about:blank\",\"title\":\"Conflict\","
                        + "\"status\":409,\"detail\":\"Order is no longer accepted\"}")
                .build());

        ApiCallResult<OrderModels.AdminOrder> result = repository.markReady("order-1");
        assertInstanceOf(ApiCallResult.Failure.class, result);
        ApiCallResult.Failure<?> failure = (ApiCallResult.Failure<?>) result;
        assertEquals(409, failure.getError().getStatus());

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/orders/order-1/ready", request.getTarget());
    }

    @Test
    void paymentUpdateUsesServerPaymentRequest() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .body("{\"id\":\"order-1\",\"status\":\"ACCEPTED\","
                        + "\"paymentStatus\":\"PAID\",\"paymentMethod\":\"VENMO\"}")
                .build());

        ApiCallResult<OrderModels.AdminOrder> result =
                repository.updatePayment("order-1", true, "VENMO");
        assertInstanceOf(ApiCallResult.Success.class, result);
        ApiCallResult.Success<?> success = (ApiCallResult.Success<?>) result;
        assertEquals("PAID", ((OrderModels.AdminOrder) success.getValue()).paymentStatus);

        RecordedRequest request = server.takeRequest();
        assertEquals("PUT", request.getMethod());
        assertEquals("/admin/v1/orders/order-1/payment", request.getTarget());
        assertEquals("{\"paid\":true,\"method\":\"VENMO\"}",
                request.getBody().utf8());
    }

    @Test
    void previewsMaskedRecipientsUsingOrderEntityIdentity() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .code(200)
                .body("{\"eventType\":\"ORDER_READY\",\"asOf\":\"2026-11-20T12:00:00Z\","
                        + "\"customerCount\":2,\"channelCounts\":{\"email\":1,\"sms\":1},"
                        + "\"items\":[{\"name\":\"Jamie\",\"emailMasked\":\"j***@example.com\","
                        + "\"phoneMasked\":\"***1234\",\"channels\":[\"EMAIL\"]}]}")
                .build());

        NotificationRecipientPreview preview =
                ((ApiCallResult.Success<NotificationRecipientPreview>) repository.preview(
                        "ORDER_READY", "order-1")).getValue();
        assertEquals(2, preview.customerCount);
        assertEquals("j***@example.com", preview.items.get(0).emailMasked);

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/notifications/recipient-preview?page=0&size=20",
                request.getTarget());
        assertEquals("{\"eventType\":\"ORDER_READY\",\"entityType\":\"ORDER\","
                + "\"entityId\":\"order-1\"}", request.getBody().utf8());
    }

    @Test
    void delayAcceptsServerNoContentAndRejectIncludesRequiredReason() throws Exception {
        server.enqueue(new MockResponse.Builder().code(202).build());
        assertInstanceOf(ApiCallResult.Success.class, repository.delay("order-1", null));
        RecordedRequest delay = server.takeRequest();
        assertEquals("POST", delay.getMethod());
        assertEquals("/admin/v1/orders/order-1/delay", delay.getTarget());

        server.enqueue(new MockResponse.Builder().code(200).body("{\"id\":\"order-1\"}").build());
        assertInstanceOf(ApiCallResult.Success.class,
                repository.reject("order-1", "Customer request"));
        RecordedRequest reject = server.takeRequest();
        assertEquals("/admin/v1/orders/order-1/reject", reject.getTarget());
        assertEquals("{\"reason\":\"Customer request\"}", reject.getBody().utf8());
    }

    @Test
    void summaryAndBakeListUseDateQuery() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"bakeDate\":\"2026-11-20\",\"pending\":2,\"accepted\":3,"
                        + "\"ready\":1,\"completed\":4,\"unpaid\":2}").build());
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"bakeDate\":\"2026-11-20\",\"generatedAt\":\"2026-11-20T12:00:00Z\","
                        + "\"orderCount\":4,\"items\":[{\"itemName\":\"Sourdough\","
                        + "\"totalQuantity\":7,\"options\":[]}]}").build());

        OrderModels.AdminSummary summary =
                ((ApiCallResult.Success<OrderModels.AdminSummary>) repository.summary(
                        "2026-11-20")).getValue();
        OrderModels.BakeList bakeList =
                ((ApiCallResult.Success<OrderModels.BakeList>) repository.bakeList(
                        "2026-11-20")).getValue();
        assertEquals(3, summary.accepted);
        assertEquals(7, bakeList.items.get(0).totalQuantity);
        assertEquals("/admin/v1/summary?date=2026-11-20", server.takeRequest().getTarget());
        assertEquals("/admin/v1/bake-list?date=2026-11-20", server.takeRequest().getTarget());
    }

    @Test
    void getDetailReturnsServerOrder() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"id\":\"order-1\",\"orderNumber\":\"#B1042\",\"status\":\"ACCEPTED\","
                        + "\"paymentStatus\":\"UNPAID\",\"totalCents\":2200}").build());

        ApiCallResult<OrderModels.AdminOrder> result = repository.get("order-1");
        assertInstanceOf(ApiCallResult.Success.class, result);
        OrderModels.AdminOrder order =
                ((ApiCallResult.Success<OrderModels.AdminOrder>) result).getValue();
        assertEquals("#B1042", order.orderNumber);
        assertEquals("ACCEPTED", order.status);

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/admin/v1/orders/order-1", request.getTarget());
    }

    @Test
    void completeMovesOrderToPickedUp() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"id\":\"order-1\",\"status\":\"COMPLETED\"}").build());

        ApiCallResult<OrderModels.AdminOrder> result = repository.complete("order-1");
        assertInstanceOf(ApiCallResult.Success.class, result);
        assertEquals("COMPLETED",
                ((ApiCallResult.Success<OrderModels.AdminOrder>) result).getValue().status);

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/orders/order-1/completed", request.getTarget());
    }

    @Test
    void cancelSendsRequiredReason() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"id\":\"order-1\",\"status\":\"CANCELLED\"}").build());

        assertInstanceOf(ApiCallResult.Success.class,
                repository.cancel("order-1", "Customer request"));

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/orders/order-1/cancel", request.getTarget());
        assertEquals("{\"reason\":\"Customer request\"}", request.getBody().utf8());
    }

    @Test
    void updatePaymentCanMarkUnpaid() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"id\":\"order-1\",\"paymentStatus\":\"UNPAID\",\"paymentMethod\":null}")
                .build());

        assertInstanceOf(ApiCallResult.Success.class,
                repository.updatePayment("order-1", false, null));

        RecordedRequest request = server.takeRequest();
        assertEquals("PUT", request.getMethod());
        assertEquals("/admin/v1/orders/order-1/payment", request.getTarget());
        String body = request.getBody().utf8();
        assertTrue(body.contains("\"paid\":false"));
        assertFalse(body.contains("\"method\""));
    }

    @Test
    void listAllPagesUntilComplete() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"items\":[{\"id\":\"o1\",\"status\":\"PENDING\"}],\"total\":2}").build());
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"items\":[{\"id\":\"o2\",\"status\":\"PENDING\"}],\"total\":2}").build());

        ApiCallResult<List<OrderModels.AdminOrder>> result = repository.listAll("2026-11-20");
        assertInstanceOf(ApiCallResult.Success.class, result);
        List<OrderModels.AdminOrder> orders =
                ((ApiCallResult.Success<List<OrderModels.AdminOrder>>) result).getValue();
        assertEquals(2, orders.size());
        assertEquals("o1", orders.get(0).id);
        assertEquals("o2", orders.get(1).id);

        assertEquals("/admin/v1/orders?date=2026-11-20&page=0&size=200",
                server.takeRequest().getTarget());
        assertEquals("/admin/v1/orders?date=2026-11-20&page=1&size=200",
                server.takeRequest().getTarget());
    }

    @Test
    void listAllStopsWhenNoMorePages() throws Exception {
        server.enqueue(new MockResponse.Builder().code(200)
                .body("{\"items\":[{\"id\":\"o1\",\"status\":\"PENDING\"}],\"total\":1}").build());

        ApiCallResult<List<OrderModels.AdminOrder>> result = repository.listAll("2026-11-20");
        assertInstanceOf(ApiCallResult.Success.class, result);
        List<OrderModels.AdminOrder> orders =
                ((ApiCallResult.Success<List<OrderModels.AdminOrder>>) result).getValue();
        assertEquals(1, orders.size());
        assertEquals(1, server.getRequestCount());
    }
}
