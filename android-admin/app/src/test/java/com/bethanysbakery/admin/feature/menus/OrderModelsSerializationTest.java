package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import org.junit.jupiter.api.Test;

/** Pure-JVM coverage of order-model JSON serialization (no Android SDK required). */
class OrderModelsSerializationTest {

    private static final Gson GSON = new GsonBuilder().create();

    @Test
    void adminOrderRoundTripsWithAllFields() {
        String json = "{\"id\":\"order-1\",\"orderNumber\":\"#B1042\",\"status\":\"ACCEPTED\","
                + "\"paymentStatus\":\"UNPAID\",\"paymentMethod\":\"VENMO\","
                + "\"menuDateId\":\"date-1\",\"bakeDate\":\"2026-11-20\","
                + "\"pickupWindow\":{\"id\":\"w1\",\"label\":\"4:00 pm\",\"startAt\":\"2026-11-20T16:00:00Z\","
                + "\"endAt\":\"2026-11-20T18:00:00Z\"},"
                + "\"customer\":{\"name\":\"Jamie Parker\",\"email\":\"jamie@example.com\","
                + "\"phone\":\"555-1234\"},"
                + "\"lines\":[{\"id\":\"l1\",\"offeringId\":\"o1\",\"itemName\":\"sourdough\","
                + "\"unitPriceCents\":800,\"quantity\":1,\"lineTotalCents\":800,"
                + "\"options\":[{\"groupName\":\"crust\",\"optionName\":\"thin\",\"priceDeltaCents\":0}],"
                + "\"notes\":\"well done\"}],"
                + "\"subtotalCents\":800,\"totalCents\":800,\"notes\":\"Please call ahead\","
                + "\"rejectionReason\":null,\"cancellationReason\":null,\"cancelledBy\":null,"
                + "\"acceptedAt\":\"2026-11-20T10:00:00Z\",\"readyAt\":null,\"completedAt\":null,"
                + "\"paidAt\":null,\"delayNotifiedAt\":null,\"delayReason\":null,"
                + "\"expiresAt\":\"2026-11-20T18:00:00Z\",\"createdAt\":\"2026-11-20T09:00:00Z\","
                + "\"updatedAt\":\"2026-11-20T10:00:00Z\","
                + "\"paymentInstructions\":{\"venmoHandle\":\"@bethanysbakery\","
                + "\"venmoDisplayName\":\"Bethany's Bakery\",\"amountCents\":800,"
                + "\"note\":\"Order #B1042\",\"venmoDeepLink\":\"venmo://pay?...\"" + "}}";

        OrderModels.AdminOrder order = GSON.fromJson(json, OrderModels.AdminOrder.class);
        assertNotNull(order);
        assertEquals("order-1", order.id);
        assertEquals("#B1042", order.orderNumber);
        assertEquals("ACCEPTED", order.status);
        assertEquals("UNPAID", order.paymentStatus);
        assertEquals("VENMO", order.paymentMethod);
        assertEquals("2026-11-20", order.bakeDate);
        assertNotNull(order.pickupWindow);
        assertEquals("4:00 pm", order.pickupWindow.label);
        assertNotNull(order.customer);
        assertEquals("Jamie Parker", order.customer.name);
        assertEquals("jamie@example.com", order.customer.email);
        assertEquals("555-1234", order.customer.phone);
        assertNotNull(order.lines);
        assertEquals(1, order.lines.size());
        assertEquals("sourdough", order.lines.get(0).itemName);
        assertEquals(1, order.lines.get(0).quantity);
        assertEquals(800, order.lines.get(0).lineTotalCents);
        assertNotNull(order.lines.get(0).options);
        assertEquals(1, order.lines.get(0).options.size());
        assertEquals("thin", order.lines.get(0).options.get(0).optionName);
        assertEquals("well done", order.lines.get(0).notes);
        assertEquals(800, order.subtotalCents);
        assertEquals(800, order.totalCents);
        assertEquals("Please call ahead", order.notes);
        assertNotNull(order.paymentInstructions);
        assertEquals("@bethanysbakery", order.paymentInstructions.venmoHandle);
        assertEquals("venmo://pay?...", order.paymentInstructions.venmoDeepLink);
        assertEquals("2026-11-20T18:00:00Z", order.expiresAt);
        assertNull(order.rejectionReason);
    }

    @Test
    void bakeListItemRoundTripsWithOptions() {
        String json = "{\"bakeDate\":\"2026-11-20\",\"generatedAt\":\"2026-11-20T12:00:00Z\","
                + "\"orderCount\":4,\"items\":[{\"offeringId\":\"o1\",\"itemName\":\"Sourdough\","
                + "\"totalQuantity\":7,\"options\":[{\"groupName\":\"size\",\"optionName\":\"loaf\","
                + "\"count\":5},{\"groupName\":\"size\",\"optionName\":\"roll\",\"count\":2}]}]}";

        OrderModels.BakeList list = GSON.fromJson(json, OrderModels.BakeList.class);
        assertNotNull(list);
        assertEquals("2026-11-20", list.bakeDate);
        assertEquals(4, list.orderCount);
        assertNotNull(list.items);
        assertEquals(1, list.items.size());
        OrderModels.BakeListItem item = list.items.get(0);
        assertEquals("Sourdough", item.itemName);
        assertEquals(7, item.totalQuantity);
        assertNotNull(item.options);
        assertEquals(2, item.options.size());
        assertEquals("size", item.options.get(0).groupName);
        assertEquals("loaf", item.options.get(0).optionName);
        assertEquals(5, item.options.get(0).count);
        assertEquals("roll", item.options.get(1).optionName);
        assertEquals(2, item.options.get(1).count);
    }

    @Test
    void adminSummaryRoundTrips() {
        String json = "{\"bakeDate\":\"2026-11-20\",\"pending\":2,\"accepted\":3,"
                + "\"ready\":1,\"completed\":4,\"unpaid\":2}";

        OrderModels.AdminSummary summary = GSON.fromJson(json, OrderModels.AdminSummary.class);
        assertNotNull(summary);
        assertEquals("2026-11-20", summary.bakeDate);
        assertEquals(2, summary.pending);
        assertEquals(3, summary.accepted);
        assertEquals(1, summary.ready);
        assertEquals(4, summary.completed);
        assertEquals(2, summary.unpaid);
    }
}
