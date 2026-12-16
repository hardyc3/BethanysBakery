package com.bethanysbakery.admin.feature.menus;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.notifications.RecipientPreviewActivity;
import android.text.InputFilter;
import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class OrderDetailActivity extends ComponentActivity {
    public static final String EXTRA_ORDER_ID = "orderId";

    private OrdersViewModel viewModel;
    private TextView title;
    private TextView status;
    private LinearLayout content;
    private LinearLayout actions;
    private String orderId;
    private OrdersViewModel.Action pendingAction;
    private OrderModels.AdminOrder pendingOrder;
    private String pendingReason;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_detail);
        title = findViewById(R.id.detailTitle);
        status = findViewById(R.id.detailStatus);
        content = findViewById(R.id.detailContent);
        actions = findViewById(R.id.detailActions);
        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        if (orderId == null || orderId.isEmpty()) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        viewModel.getDetailState().observe(this, this::render);
        viewModel.getPreviewState().observe(this, this::renderPreview);
        viewModel.loadOrder(orderId);
    }

    private void render(OrdersViewModel.DetailState state) {
        if (state.loading && state.order == null) {
            status.setText(R.string.detail_loading);
            return;
        }
        if (state.order == null) {
            status.setText(state.error == null ? getString(R.string.detail_unavailable)
                    : errorText(state.error));
            return;
        }
        OrderModels.AdminOrder order = state.order;
        title.setText(getString(R.string.order_detail_title, order.orderNumber));
        status.setText(state.message == null ? getString(R.string.order_status, order.status)
                : state.message);
        content.removeAllViews();
        actions.removeAllViews();

        addSection(getString(R.string.customer_contact));
        addText(order.customer == null ? "" : order.customer.name, true);
        if (order.customer != null && order.customer.phone != null) {
            addText(order.customer.phone, false);
            addButton(getString(R.string.call_customer), () -> dial(order.customer.phone));
        }
        if (order.customer != null && order.customer.email != null) {
            addText(order.customer.email, false);
            addButton(getString(R.string.copy_email), () -> copy(order.customer.email));
            addButton(getString(R.string.email_customer), () -> email(order.customer.email));
        }

        addSection(getString(R.string.order_lines));
        if (order.lines != null) {
            for (OrderModels.OrderLine line : order.lines) {
                addText(getString(R.string.order_item_line, line.quantity, line.itemName,
                        money(line.lineTotalCents)), true);
                if (line.options != null) {
                    for (OrderModels.OrderLineOption option : line.options) {
                        addText(getString(R.string.order_option_line, option.groupName,
                                option.optionName), false);
                    }
                }
                if (line.notes != null && !line.notes.isEmpty()) {
                    addText(getString(R.string.order_item_notes, line.notes), false);
                }
            }
        }
        if (order.notes != null && !order.notes.isEmpty()) {
            addSection(getString(R.string.order_notes, order.notes));
        }
        addText(getString(R.string.order_subtotal, money(order.subtotalCents)), false);
        addText(getString(R.string.order_total_value, money(order.totalCents)), true);
        addText(getString(R.string.order_payment, order.paymentMethod == null
                ? order.paymentStatus : order.paymentStatus + " \u00b7 " + order.paymentMethod), false);
        if (order.pickupWindow != null) {
            addText(getString(R.string.order_pickup, order.bakeDate,
                    order.pickupWindow.label), false);
        }
        addTimestamp("Created", order.createdAt);
        addTimestamp("Expires", order.expiresAt);
        addTimestamp("Accepted", order.acceptedAt);
        addTimestamp("Ready", order.readyAt);
        addTimestamp("Picked up", order.completedAt);
        addTimestamp("Paid", order.paidAt);
        addTimestamp("Delay notified", order.delayNotifiedAt);
        addReason(order.rejectionReason);
        addReason(order.cancellationReason);
        addReason(order.delayReason);

        addActions(order);
    }

    private void addActions(OrderModels.AdminOrder order) {
        if (OrderStateMapping.canAccept(order.status)) {
            addButton(getString(R.string.accept_order),
                    () -> preview(OrdersViewModel.Action.ACCEPT, order, null));
        }
        if (OrderStateMapping.canReject(order.status)) {
            addButton(getString(R.string.reject_order), () ->
                    requestReason(OrdersViewModel.Action.REJECT, order, true));
        }
        if (OrderStateMapping.canMarkReady(order.status)) {
            addButton(getString(R.string.mark_ready_notify),
                    () -> preview(OrdersViewModel.Action.READY, order, null));
        }
        if (OrderStateMapping.canMarkCompleted(order.status)) {
            addButton(getString(R.string.mark_picked_up), () -> confirm(
                    OrdersViewModel.Action.COMPLETE, order, null));
        }
        if (OrderStateMapping.canNotifyDelay(order.status)) {
            addButton(getString(R.string.notify_delay), () ->
                    requestReason(OrdersViewModel.Action.DELAY, order, false));
        }
        if (OrderStateMapping.canCancel(order.status)) {
            addButton(getString(R.string.cancel_order), () ->
                    requestReason(OrdersViewModel.Action.CANCEL, order, true));
        }
        if (canPay(order.status)) {
            if ("UNPAID".equals(order.paymentStatus)) {
                addButton(getString(R.string.confirm_venmo_payment),
                        () -> choosePaymentMethod(order));
            } else {
                addButton(getString(R.string.mark_unpaid), () ->
                        confirm(OrdersViewModel.Action.MARK_UNPAID, order, null));
            }
        }
    }

    private void requestReason(OrdersViewModel.Action action, OrderModels.AdminOrder order,
                               boolean required) {
        EditText input = new EditText(this);
        input.setHint(R.string.order_reason);
        input.setMinLines(2);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(action == OrdersViewModel.Action.REJECT
                        ? R.string.reject_order : action == OrdersViewModel.Action.CANCEL
                        ? R.string.cancel_order : R.string.notify_delay)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.continue_label, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String reason = input.getText().toString().trim();
                    if (required && reason.isEmpty()) {
                        input.setError(getString(R.string.reason_required));
                    } else {
                        dialog.dismiss();
                        preview(action, order, reason.isEmpty() ? null : reason);
                    }
                }));
        dialog.show();
    }

    private void preview(OrdersViewModel.Action action, OrderModels.AdminOrder order,
                         String reason) {
        pendingAction = action;
        pendingOrder = order;
        pendingReason = reason;
        viewModel.preview(eventType(action), "ORDER", order.id);
    }

    private void renderPreview(OrdersViewModel.PreviewState result) {
        if (result.loading) {
            status.setText(R.string.loading_recipient_preview);
            return;
        }
        if (result.error != null) {
            status.setText(errorText(result.error));
            pendingAction = null;
            pendingOrder = null;
            pendingReason = null;
            return;
        }
        if (result.preview == null || pendingAction == null || pendingOrder == null) return;
        NotificationRecipientPreview preview = result.preview;
        OrdersViewModel.Action action = pendingAction;
        OrderModels.AdminOrder order = pendingOrder;
        String reason = pendingReason;
        pendingAction = null;
        pendingOrder = null;
        pendingReason = null;

        RecipientChannelCounts counts = preview.channelCounts;
        StringBuilder confirmation = new StringBuilder();
        confirmation.append(getString(R.string.order_notification_channels,
                preview.customerCount, counts == null ? 0 : counts.email,
                counts == null ? 0 : counts.sms));
        if (action == OrdersViewModel.Action.READY) {
            confirmation.append("\n").append(getString(R.string.orders_notification_note));
        } else if (action == OrdersViewModel.Action.DELAY) {
            confirmation.append("\n").append(getString(R.string.delay_preview_note));
            if (reason != null) {
                confirmation.append("\n").append(getString(R.string.delay_reason_display,
                        reason));
            }
        } else if (action == OrdersViewModel.Action.REJECT) {
            confirmation.append("\n").append(getString(R.string.reject_warning));
            if (reason != null) {
                confirmation.append("\n").append(getString(R.string.reject_reason_display,
                        reason));
            }
        }
        if (preview.asOf != null) {
            confirmation.append("\n\n").append(getString(R.string.recipients_as_of_note,
                    MenuDateUtils.formatDenverDateTime(preview.asOf)));
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.preview_notification_title,
                        preview.eventType == null ? "" : preview.eventType.replace('_', ' ')))
                .setMessage(confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.preview_masked_recipients, (dialog, which) -> {
                    Intent intent = new Intent(this, RecipientPreviewActivity.class);
                    intent.putExtra(RecipientPreviewActivity.EXTRA_EVENT_TYPE, preview.eventType);
                    intent.putExtra(RecipientPreviewActivity.EXTRA_ENTITY_TYPE, "ORDER");
                    intent.putExtra(RecipientPreviewActivity.EXTRA_ENTITY_ID, order.id);
                    startActivity(intent);
                })
                .setPositiveButton(R.string.confirm_action, (dialog, which) ->
                        viewModel.execute(action, order, reason))
                .show();
    }

    private void confirm(OrdersViewModel.Action action, OrderModels.AdminOrder order,
                         String reason) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.action_confirmation, actionLabel(action),
                        order.orderNumber))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.confirm_action, (dialog, which) ->
                        viewModel.execute(action, order, reason))
                .show();
    }

    private void choosePaymentMethod(OrderModels.AdminOrder order) {
        String[] methods = {"Venmo", "Cash", "Other"};
        String[] values = {"VENMO", "CASH", "OTHER"};
        new AlertDialog.Builder(this)
                .setTitle(R.string.payment_method_title)
                .setItems(methods, (dialog, which) ->
                        confirm(OrdersViewModel.Action.MARK_PAID, order, values[which]))
                .show();
    }

    private void addSection(String value) {
        TextView text = text(value, 16, true);
        text.setPadding(0, 14, 0, 4);
        content.addView(text);
    }

    private void addText(String value, boolean bold) {
        content.addView(text(value, 14, bold));
    }

    private void addTimestamp(String name, String timestamp) {
        if (timestamp != null && !timestamp.isEmpty()) {
            addText(getString(R.string.order_timestamp, name, formatTimestamp(timestamp)), false);
        }
    }

    private String formatTimestamp(String value) {
        return MenuDateUtils.formatDenverDateTime(value);
    }

    private void addReason(String reason) {
        if (reason != null && !reason.isEmpty()) {
            addText(getString(R.string.order_reason_display, reason), false);
        }
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private void addButton(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        actions.addView(button);
    }

    private void dial(String phone) {
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone))));
    }

    private void email(String address) {
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null));
        startActivity(intent);
    }

    private void copy(String value) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Customer email", value));
        Toast.makeText(this, R.string.email_copied, Toast.LENGTH_SHORT).show();
    }

    private String eventType(OrdersViewModel.Action action) {
        switch (action) {
            case ACCEPT: return "ORDER_ACCEPTED";
            case READY: return "ORDER_READY";
            case REJECT: return "ORDER_REJECTED";
            case CANCEL: return "ORDER_CANCELLED";
            case DELAY: return "ORDER_DELAYED";
            default: throw new IllegalArgumentException("Action has no notification preview");
        }
    }

    private String actionLabel(OrdersViewModel.Action action) {
        switch (action) {
            case COMPLETE: return getString(R.string.mark_picked_up);
            case MARK_UNPAID: return getString(R.string.mark_unpaid);
            case MARK_PAID: return getString(R.string.confirm_venmo_payment);
            default: return action.name();
        }
    }

    private boolean canPay(String state) {
        return !("REJECTED".equals(state) || "CANCELLED".equals(state)
                || "EXPIRED".equals(state));
    }

    private String money(int cents) {
        return String.format(Locale.US, "$%.2f", cents / 100.0);
    }

    private String errorText(ApiError error) {
        return error.getDetail() == null ? error.getTitle() : error.getDetail();
    }
}
