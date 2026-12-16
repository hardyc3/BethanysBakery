package com.bethanysbakery.admin.feature.notifications;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.menus.MenuDateUtils;
import com.bethanysbakery.admin.feature.menus.MenuEditorActivity;
import com.bethanysbakery.admin.feature.menus.OrderDetailActivity;

import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Admin notification queue: filter by delivery state, inspect sanitized errors, and retry failed
 * or suppressed notifications after confirmation. Destinations shown here are always masked.
 */
@AndroidEntryPoint
public final class NotificationQueueActivity extends ComponentActivity {

    private NotificationQueueViewModel viewModel;
    private ScrollView scroll;
    private TextView count;
    private TextView status;
    private LinearLayout list;
    private Button loadMore;
    private Button refresh;
    private Button failedFilter;
    private Button queuedFilter;
    private Button sentFilter;
    private Button suppressedFilter;
    private float pullStartY = -1f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification_queue);

        scroll = findViewById(R.id.notificationQueueScroll);
        count = findViewById(R.id.notificationQueueCount);
        status = findViewById(R.id.notificationQueueStatus);
        list = findViewById(R.id.notificationQueueList);
        loadMore = findViewById(R.id.notificationQueueLoadMore);
        refresh = findViewById(R.id.notificationQueueRefresh);
        failedFilter = findViewById(R.id.notificationFilterFailed);
        queuedFilter = findViewById(R.id.notificationFilterQueued);
        sentFilter = findViewById(R.id.notificationFilterSent);
        suppressedFilter = findViewById(R.id.notificationFilterSuppressed);

        viewModel = new ViewModelProvider(this).get(NotificationQueueViewModel.class);
        failedFilter.setOnClickListener(v -> viewModel.setFilter(
                NotificationQueueViewModel.Filter.FAILED));
        queuedFilter.setOnClickListener(v -> viewModel.setFilter(
                NotificationQueueViewModel.Filter.QUEUED));
        sentFilter.setOnClickListener(v -> viewModel.setFilter(
                NotificationQueueViewModel.Filter.SENT));
        suppressedFilter.setOnClickListener(v -> viewModel.setFilter(
                NotificationQueueViewModel.Filter.SUPPRESSED));
        refresh.setOnClickListener(v -> viewModel.load());
        loadMore.setOnClickListener(v -> viewModel.loadMore());
        scroll.setOnTouchListener(this::onQueueTouch);

        viewModel.getState().observe(this, this::render);
        viewModel.load();
    }

    @SuppressLint("ClickableViewAccessibility")
    private boolean onQueueTouch(View ignored, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pullStartY = scroll.getScrollY() == 0 ? event.getY() : -1f;
                break;
            case MotionEvent.ACTION_UP:
                if (pullStartY >= 0 && event.getY() - pullStartY > dp(120)) {
                    viewModel.load();
                }
                pullStartY = -1f;
                break;
            case MotionEvent.ACTION_CANCEL:
                pullStartY = -1f;
                break;
            default:
                break;
        }
        return false;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void render(NotificationQueueViewModel.QueueState state) {
        setFilterState(failedFilter, state.filter == NotificationQueueViewModel.Filter.FAILED);
        setFilterState(queuedFilter, state.filter == NotificationQueueViewModel.Filter.QUEUED);
        setFilterState(sentFilter, state.filter == NotificationQueueViewModel.Filter.SENT);
        setFilterState(suppressedFilter,
                state.filter == NotificationQueueViewModel.Filter.SUPPRESSED);

        boolean busy = state.loading || state.retrying;
        refresh.setEnabled(!busy);
        count.setText(getString(R.string.notification_queue_count, state.total));

        String message = null;
        if (state.error != null) message = errorText(state.error);
        else if (state.message != null) message = state.message;
        if (message == null && state.loading && state.items.isEmpty()) {
            message = getString(R.string.notification_queue_loading);
        }
        status.setText(message == null ? "" : message);
        status.setVisibility(message == null ? View.GONE : View.VISIBLE);

        list.removeAllViews();
        if (state.items.isEmpty() && !state.loading && state.error == null) {
            addText(list, getString(R.string.notification_queue_empty), 15, false);
        } else {
            for (NotificationModels.NotificationItem item : state.items) {
                list.addView(notificationCard(item, busy));
            }
        }

        loadMore.setVisibility(state.hasMore() ? View.VISIBLE : View.GONE);
        loadMore.setEnabled(!busy);
        loadMore.setText(state.loading ? getString(R.string.notification_queue_loading_more)
                : getString(R.string.notification_queue_load_more));
    }

    private void setFilterState(Button button, boolean selected) {
        button.setSelected(selected);
        button.setEnabled(!selected);
    }

    private View notificationCard(NotificationModels.NotificationItem item, boolean busy) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16, 12, 16, 12);
        card.setBackgroundColor(0xFFFFFFFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        card.setLayoutParams(params);

        card.addView(text(eventLabel(item.eventType), 17, true));
        String recipient = "ADMIN".equals(item.recipientType)
                ? getString(R.string.notification_recipient_admin)
                : getString(R.string.notification_recipient_customer);
        card.addView(text(recipient + "  ·  " + statusLabel(item.status), 13, false));
        card.addView(text(entityLabel(item), 13, false));

        if ("ORDER".equals(item.entityType) || "MENU".equals(item.entityType)) {
            Button open = new Button(this);
            open.setText("ORDER".equals(item.entityType)
                    ? R.string.notification_open_order : R.string.notification_open_menu);
            open.setOnClickListener(v -> openEntity(item));
            card.addView(open);
        }

        if (item.deliveries != null) {
            for (NotificationModels.NotificationDelivery delivery : item.deliveries) {
                String line = NotificationTextSanitizer.channelSummary(delivery.channel,
                        delivery.destinationMasked, statusLabel(delivery.status));
                card.addView(text(line, 13, false));
                String error = NotificationTextSanitizer.sanitize(delivery.lastError);
                if (error != null) {
                    card.addView(text(getString(R.string.notification_delivery_error,
                            channelLabel(delivery.channel), error), 12, false));
                }
            }
        }

        card.addView(text(getString(R.string.notification_attempts, item.attempts), 13, false));
        String lastError = NotificationTextSanitizer.sanitize(item.lastError);
        if (lastError != null) {
            card.addView(text(getString(R.string.notification_last_error, lastError), 13, false));
        }
        if (item.createdAt != null) {
            card.addView(text(getString(R.string.notification_created,
                    MenuDateUtils.formatDenverDateTime(item.createdAt)), 12, false));
        }
        if (item.scheduledAt != null) {
            card.addView(text(getString(R.string.notification_scheduled,
                    MenuDateUtils.formatDenverDateTime(item.scheduledAt)), 12, false));
        }
        if (item.sentAt != null) {
            card.addView(text(getString(R.string.notification_sent,
                    MenuDateUtils.formatDenverDateTime(item.sentAt)), 12, false));
        }

        if (isRetryable(item.status)) {
            Button retry = new Button(this);
            retry.setText(R.string.notification_retry);
            retry.setEnabled(!busy);
            retry.setOnClickListener(v -> confirmRetry(item));
            card.addView(retry);
        }
        return card;
    }

    private boolean isRetryable(String status) {
        return "FAILED".equals(status) || "SUPPRESSED".equals(status);
    }

    private void confirmRetry(NotificationModels.NotificationItem item) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.retry_notification_title)
                .setMessage(R.string.retry_notification_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.notification_retry,
                        (dialog, which) -> viewModel.retry(item.id))
                .show();
    }

    private void openEntity(NotificationModels.NotificationItem item) {
        if (item.entityId == null) return;
        if ("ORDER".equals(item.entityType)) {
            startActivity(new Intent(this, OrderDetailActivity.class)
                    .putExtra(OrderDetailActivity.EXTRA_ORDER_ID, item.entityId));
            return;
        }
        if ("MENU".equals(item.entityType)) {
            startActivity(new Intent(this, MenuEditorActivity.class)
                    .putExtra(MenuEditorActivity.EXTRA_MENU_ID, item.entityId));
        }
    }

    private String entityLabel(NotificationModels.NotificationItem item) {
        String id = shortId(item.entityId);
        if ("ORDER".equals(item.entityType)) {
            return getString(R.string.notification_entity_order, id);
        }
        if ("MENU".equals(item.entityType)) {
            return getString(R.string.notification_entity_menu, id);
        }
        if ("MENU_DATE".equals(item.entityType)) {
            return getString(R.string.notification_entity_menu_date, id);
        }
        return item.entityType == null ? "" : item.entityType;
    }

    private String shortId(String id) {
        if (id == null || id.isEmpty()) return "—";
        return id.length() <= 8 ? id : id.substring(0, 8);
    }

    private String eventLabel(String eventType) {
        if (eventType == null || eventType.isEmpty()) return "Notification";
        return eventType.replace('_', ' ');
    }

    private String statusLabel(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        return raw.replace('_', ' ');
    }

    private String channelLabel(String channel) {
        if (channel == null) return "";
        return channel.toUpperCase(Locale.US);
    }

    private String errorText(ApiError error) {
        String detail = NotificationTextSanitizer.sanitize(error.getDetail());
        if (detail != null) return detail;
        String title = NotificationTextSanitizer.sanitize(error.getTitle());
        return title == null ? getString(R.string.notification_retry_failed) : title;
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private void addText(LinearLayout parent, String value, int size, boolean bold) {
        parent.addView(text(value, size, bold));
    }
}
