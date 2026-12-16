package com.bethanysbakery.admin.feature.menus;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.notifications.RecipientPreviewActivity;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@AndroidEntryPoint
public class OrdersFragment extends Fragment {
    public static final String ARG_DATE = "bakeDate";
    private static final ZoneId BAKERY_ZONE = ZoneId.of("America/Denver");
    private OrdersViewModel viewModel;
    private Button dateButton;
    private Button refreshButton;
    private Button allFilter;
    private Button prepFilter;
    private Button readyFilter;
    private TextView countText;
    private TextView statusText;
    private LinearLayout ordersList;
    private OrdersViewModel.Action pendingAction;
    private OrderModels.AdminOrder pendingOrder;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_orders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        dateButton = view.findViewById(R.id.ordersDate);
        refreshButton = view.findViewById(R.id.ordersRefresh);
        allFilter = view.findViewById(R.id.filterAll);
        prepFilter = view.findViewById(R.id.filterToPrep);
        readyFilter = view.findViewById(R.id.filterReady);
        countText = view.findViewById(R.id.ordersCount);
        statusText = view.findViewById(R.id.ordersStatus);
        ordersList = view.findViewById(R.id.ordersList);

        dateButton.setOnClickListener(v -> chooseDate());
        refreshButton.setOnClickListener(v -> viewModel.load());
        allFilter.setOnClickListener(v ->
                viewModel.setFilter(OrderStateMapping.Filter.ALL));
        prepFilter.setOnClickListener(v ->
                viewModel.setFilter(OrderStateMapping.Filter.TO_PREP));
        readyFilter.setOnClickListener(v ->
                viewModel.setFilter(OrderStateMapping.Filter.READY));
        view.findViewById(R.id.openBakeList).setOnClickListener(v -> openBakeList());

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getPreviewState().observe(getViewLifecycleOwner(), this::renderPreview);
        String initialDate = getArguments() == null ? null
                : getArguments().getString(ARG_DATE);
        if (initialDate == null) viewModel.load();
        else viewModel.setDate(initialDate);
    }

    private void chooseDate() {
        LocalDate selected = LocalDate.parse(viewModel.getLastState().date);
        new DatePickerDialog(requireContext(), (picker, year, month, day) ->
                viewModel.setDate(LocalDate.of(year, month + 1, day).toString()),
                selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth())
                .show();
    }

    private void openBakeList() {
        Intent intent = new Intent(requireContext(), BakeListActivity.class);
        intent.putExtra(BakeListActivity.EXTRA_DATE, viewModel.getLastState().date);
        startActivity(intent);
    }

    private void render(OrdersViewModel.UiState state) {
        dateButton.setText(formatDate(state.date));
        countText.setText(getString(R.string.orders_count, state.orders.size()));
        allFilter.setText(getString(R.string.filter_orders_all_count, state.orders.size()));
        prepFilter.setText(getString(R.string.to_prep_count, state.prepCount()));
        readyFilter.setText(getString(R.string.ready_count, state.readyCount()));
        setFilterState(allFilter, state.filter == OrderStateMapping.Filter.ALL);
        setFilterState(prepFilter, state.filter == OrderStateMapping.Filter.TO_PREP);
        setFilterState(readyFilter, state.filter == OrderStateMapping.Filter.READY);
        refreshButton.setEnabled(!state.loading);
        statusText.setText(state.message == null ? errorMessage(state.error) : state.message);
        ordersList.removeAllViews();
        if (state.loading && state.orders.isEmpty()) {
            addText(ordersList, getString(R.string.loading_orders), 15, false);
            return;
        }
        Map<String, List<OrderModels.AdminOrder>> groups = grouped(state.visibleOrders());
        if (groups.isEmpty()) {
            addText(ordersList, getString(R.string.no_orders_for_date), 15, false);
            return;
        }
        for (Map.Entry<String, List<OrderModels.AdminOrder>> entry : groups.entrySet()) {
            addSlotHeader(state, entry.getKey(), entry.getValue());
            for (OrderModels.AdminOrder order : entry.getValue()) {
                ordersList.addView(orderCard(order));
            }
        }
        addText(ordersList, getString(R.string.orders_notification_note), 13, false);
    }

    private void setFilterState(Button button, boolean selected) {
        button.setSelected(selected);
        button.setEnabled(!selected);
    }

    private Map<String, List<OrderModels.AdminOrder>> grouped(
            List<OrderModels.AdminOrder> orders) {
        List<OrderModels.AdminOrder> sorted = new ArrayList<>(orders);
        sorted.sort(Comparator.comparing(order -> slotKey(order),
                Comparator.nullsLast(String::compareTo)));
        Map<String, List<OrderModels.AdminOrder>> groups = new LinkedHashMap<>();
        for (OrderModels.AdminOrder order : sorted) {
            String key = slotKey(order);
            groups.computeIfAbsent(key == null ? "" : key, ignored -> new ArrayList<>()).add(order);
        }
        return groups;
    }

    private String slotKey(OrderModels.AdminOrder order) {
        return order.pickupWindow == null ? null
                : order.pickupWindow.startAt == null
                ? order.pickupWindow.label : order.pickupWindow.startAt;
    }

    private void addSlotHeader(OrdersViewModel.UiState state, String key,
                               List<OrderModels.AdminOrder> orders) {
        LinearLayout row = verticalRow();
        TextView title = text(formatSlot(key, orders), 16, true);
        TextView capacity = text(capacityLabel(state, orders), 13, false);
        row.addView(title);
        row.addView(capacity);
        ordersList.addView(row);
    }

    private View orderCard(OrderModels.AdminOrder order) {
        LinearLayout card = verticalRow();
        card.setBackgroundColor(0xFFFFFFFF);
        TextView customer = text(order.customer == null ? getString(R.string.unknown)
                : order.customer.name, 17, true);
        card.addView(customer);
        card.addView(text(getString(R.string.order_number_total, order.orderNumber,
                money(order.totalCents)), 14, false));
        card.addView(text(orderItemsSummary(order), 14, false));
        String payment = "PAID".equals(order.paymentStatus)
                ? getString(R.string.paid) : getString(R.string.payment_pending);
        card.addView(text(payment + "  \u00b7  " + statusLabel(order.status), 13, false));

        if ("UNPAID".equals(order.paymentStatus) && canPay(order.status)) {
            addButton(card, getString(R.string.confirm_venmo_payment),
                    () -> confirmPayment(order));
        }
        if (OrderStateMapping.canAccept(order.status)) {
            addButton(card, getString(R.string.accept_order),
                    () -> preparePreviewAction(OrdersViewModel.Action.ACCEPT, order));
        }
        if (OrderStateMapping.canMarkReady(order.status)) {
            addButton(card, getString(R.string.mark_ready_notify),
                    () -> preparePreviewAction(OrdersViewModel.Action.READY, order));
        }
        if (OrderStateMapping.canMarkCompleted(order.status)) {
            addButton(card, getString(R.string.mark_picked_up),
                    () -> confirmCompletion(order));
        }
        addButton(card, getString(R.string.order_details), () -> openDetail(order.id));
        return card;
    }

    private boolean canPay(String status) {
        return !("REJECTED".equals(status) || "CANCELLED".equals(status)
                || "EXPIRED".equals(status));
    }

    private void confirmPayment(OrderModels.AdminOrder order) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.confirm_payment_title)
                .setMessage(R.string.confirm_payment_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.confirm_action, (dialog, which) ->
                        viewModel.execute(OrdersViewModel.Action.MARK_PAID, order, null))
                .show();
    }

    private void confirmCompletion(OrderModels.AdminOrder order) {
        new AlertDialog.Builder(requireContext())
                .setMessage(getString(R.string.action_confirmation,
                        getString(R.string.mark_picked_up), order.orderNumber))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.confirm_action, (dialog, which) ->
                        viewModel.execute(OrdersViewModel.Action.COMPLETE, order, null))
                .show();
    }

    private void preparePreviewAction(OrdersViewModel.Action action,
                                      OrderModels.AdminOrder order) {
        pendingAction = action;
        pendingOrder = order;
        viewModel.preview(action == OrdersViewModel.Action.ACCEPT
                ? "ORDER_ACCEPTED" : "ORDER_READY", "ORDER", order.id);
    }

    private void renderPreview(OrdersViewModel.PreviewState result) {
        if (result.loading) {
            statusText.setText(R.string.loading_recipient_preview);
            return;
        }
        if (result.error != null) {
            statusText.setText(errorMessage(result.error));
            pendingAction = null;
            pendingOrder = null;
            return;
        }
        if (result.preview == null || pendingAction == null || pendingOrder == null) return;
        NotificationRecipientPreview preview = result.preview;
        OrdersViewModel.Action action = pendingAction;
        OrderModels.AdminOrder order = pendingOrder;
        pendingAction = null;
        pendingOrder = null;
        RecipientChannelCounts counts = preview.channelCounts;
        StringBuilder confirmation = new StringBuilder(getString(
                R.string.order_notification_channels, preview.customerCount,
                counts == null ? 0 : counts.email, counts == null ? 0 : counts.sms));
        confirmation.append("\n").append(getString(R.string.orders_notification_note));
        if (preview.asOf != null) {
            confirmation.append("\n\n").append(getString(R.string.recipients_as_of_note,
                    MenuDateUtils.formatDenverDateTime(preview.asOf)));
        }
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.preview_notification_title,
                        preview.eventType == null ? ""
                                : preview.eventType.replace('_', ' ')))
                .setMessage(confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.preview_masked_recipients, (ignored, which) ->
                        openRecipientPreview(preview, order.id))
                .setPositiveButton(R.string.confirm_action, (ignored, which) ->
                        viewModel.execute(action, order, null))
                .create();
        dialog.show();
    }

    private void openRecipientPreview(NotificationRecipientPreview preview, String orderId) {
        Intent intent = new Intent(requireContext(), RecipientPreviewActivity.class);
        intent.putExtra(RecipientPreviewActivity.EXTRA_EVENT_TYPE, preview.eventType);
        intent.putExtra(RecipientPreviewActivity.EXTRA_ENTITY_TYPE, "ORDER");
        intent.putExtra(RecipientPreviewActivity.EXTRA_ENTITY_ID, orderId);
        startActivity(intent);
    }

    private void openDetail(String orderId) {
        Intent intent = new Intent(requireContext(), OrderDetailActivity.class);
        intent.putExtra(OrderDetailActivity.EXTRA_ORDER_ID, orderId);
        startActivity(intent);
    }

    private String capacityLabel(OrdersViewModel.UiState state,
                                 List<OrderModels.AdminOrder> orders) {
        PickupWindow window = findWindow(state.menu, orders.get(0));
        if (window == null || window.maxOrders == null) {
            return getString(R.string.slot_orders,
                    bookedCount(state.orders, orders.get(0)));
        }
        return getString(R.string.slot_capacity,
                bookedCount(state.orders, orders.get(0)), window.maxOrders);
    }

    private int bookedCount(List<OrderModels.AdminOrder> allOrders,
                            OrderModels.AdminOrder groupOrder) {
        int booked = 0;
        for (OrderModels.AdminOrder order : allOrders) {
            if (sameWindow(order, groupOrder) && isBooked(order.status)) booked++;
        }
        return booked;
    }

    private boolean sameWindow(OrderModels.AdminOrder left, OrderModels.AdminOrder right) {
        return left.pickupWindow != null && right.pickupWindow != null
                && left.pickupWindow.id != null
                && left.pickupWindow.id.equals(right.pickupWindow.id);
    }

    private boolean isBooked(String status) {
        return "PENDING".equals(status) || "ACCEPTED".equals(status)
                || "READY".equals(status) || "COMPLETED".equals(status);
    }

    private PickupWindow findWindow(Menu menu, OrderModels.AdminOrder order) {
        if (menu == null || order.pickupWindow == null) return null;
        if (menu.dates == null) return null;
        for (MenuDate date : menu.dates) {
            if (date.pickupWindows == null) continue;
            for (PickupWindow window : date.pickupWindows) {
                if (window.id != null && window.id.equals(order.pickupWindow.id)) return window;
            }
        }
        return null;
    }

    private String formatSlot(String key, List<OrderModels.AdminOrder> orders) {
        if (key != null && key.contains("T")) {
            try {
                return DateTimeFormatter.ofPattern("h:mm a", Locale.US)
                        .withZone(BAKERY_ZONE).format(Instant.parse(key));
            } catch (RuntimeException ignored) {
                // Fall back to the server's display label below.
            }
        }
        OrderModels.AdminOrder first = orders.get(0);
        return first.pickupWindow == null || first.pickupWindow.label == null
                ? getString(R.string.pickup_time_unknown) : first.pickupWindow.label;
    }

    private String orderItemsSummary(OrderModels.AdminOrder order) {
        if (order.lines == null || order.lines.isEmpty()) return getString(R.string.no_order_items);
        StringBuilder summary = new StringBuilder();
        for (OrderModels.OrderLine line : order.lines) {
            if (summary.length() > 0) summary.append(" \u00b7 ");
            summary.append(line.quantity).append(' ').append(line.itemName);
        }
        return summary.toString();
    }

    private String statusLabel(String status) {
        if ("READY".equals(status)) return getString(R.string.ready_for_pickup);
        if ("COMPLETED".equals(status)) return getString(R.string.picked_up);
        if ("PENDING".equals(status)) return getString(R.string.pending_acceptance);
        if ("REJECTED".equals(status)) return getString(R.string.rejected);
        if ("CANCELLED".equals(status)) return getString(R.string.cancelled);
        if ("EXPIRED".equals(status)) return getString(R.string.expired);
        return getString(R.string.to_prepare);
    }

    private LinearLayout verticalRow() {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(16, 12, 16, 12);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = 10;
        row.setLayoutParams(params);
        return row;
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(requireContext());
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private void addText(LinearLayout parent, String value, int size, boolean bold) {
        parent.addView(text(value, size, bold));
    }

    private void addButton(LinearLayout parent, String label, Runnable action) {
        Button button = new Button(requireContext());
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        parent.addView(button);
    }

    private String formatDate(String date) {
        try {
            return DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
                    .format(LocalDate.parse(date)) + "  \u2304";
        } catch (RuntimeException ignored) {
            return date;
        }
    }

    private String money(int cents) {
        return String.format(Locale.US, "$%.2f", cents / 100.0);
    }

    private String errorMessage(ApiError error) {
        if (error == null) return "";
        return error.getDetail() == null ? error.getTitle() : error.getDetail();
    }
}
