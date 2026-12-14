package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Pure-Java coverage of ViewModel UiState: filter/status mapping and capacity math. */
class OrdersViewModelUiStateTest {

    private static OrderModels.AdminOrder order(String id, String status) {
        OrderModels.AdminOrder o = new OrderModels.AdminOrder();
        o.id = id;
        o.orderNumber = "#" + id;
        o.status = status;
        o.paymentStatus = "UNPAID";
        return o;
    }

    private OrderModels.AdminSummary summary(long pending, long accepted, long ready,
                                             long completed, long unpaid) {
        OrderModels.AdminSummary s = new OrderModels.AdminSummary();
        s.pending = pending;
        s.accepted = accepted;
        s.ready = ready;
        s.completed = completed;
        s.unpaid = unpaid;
        return s;
    }

    @Test
    void visibleOrdersHonorsToPrepFilter() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        orders.add(order("a", "PENDING"));
        orders.add(order("b", "ACCEPTED"));
        orders.add(order("c", "READY"));
        orders.add(order("d", "COMPLETED"));

        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.TO_PREP, false, null, null);

        assertEquals(2, state.visibleOrders().size());
        assertEquals("a", state.visibleOrders().get(0).id);
        assertEquals("b", state.visibleOrders().get(1).id);
    }

    @Test
    void visibleOrdersHonorsReadyAndPickedUpFilters() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        orders.add(order("a", "PENDING"));
        orders.add(order("b", "ACCEPTED"));
        orders.add(order("c", "READY"));
        orders.add(order("d", "COMPLETED"));

        OrdersViewModel.UiState readyState = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.READY, false, null, null);
        assertEquals(1, readyState.visibleOrders().size());
        assertEquals("c", readyState.visibleOrders().get(0).id);

        OrdersViewModel.UiState pickedUpState = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.PICKED_UP, false, null, null);
        assertEquals(1, pickedUpState.visibleOrders().size());
        assertEquals("d", pickedUpState.visibleOrders().get(0).id);

        OrdersViewModel.UiState allState = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);
        assertEquals(4, allState.visibleOrders().size());
    }

    @Test
    void prepCountUsesSummaryWhenPresent() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        orders.add(order("a", "PENDING"));
        orders.add(order("b", "PENDING"));

        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                orders, summary(2, 3, 1, 4, 2), null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);

        assertEquals(5, state.prepCount()); // summary.pending + summary.accepted
    }

    @Test
    void prepCountFallsBackToOrdersWithoutSummary() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        orders.add(order("a", "PENDING"));
        orders.add(order("b", "ACCEPTED"));
        orders.add(order("c", "READY"));

        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);

        assertEquals(2, state.prepCount());
    }

    @Test
    void readyCountUsesSummaryWhenPresent() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();

        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                orders, summary(0, 0, 6, 0, 0), null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);

        assertEquals(6, state.readyCount());
    }

    @Test
    void readyCountFallsBackToOrdersWithoutSummary() {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        orders.add(order("a", "READY"));
        orders.add(order("b", "READY"));
        orders.add(order("c", "PENDING"));

        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                orders, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);

        assertEquals(2, state.readyCount());
    }

    @Test
    void emptyStateIsSafe() {
        OrdersViewModel.UiState state = new OrdersViewModel.UiState(
                null, null, null, null, LocalDate.now().toString(),
                OrderStateMapping.Filter.ALL, false, null, null);

        assertEquals(0, state.visibleOrders().size());
        assertEquals(0, state.prepCount());
        assertEquals(0, state.readyCount());
    }
}
