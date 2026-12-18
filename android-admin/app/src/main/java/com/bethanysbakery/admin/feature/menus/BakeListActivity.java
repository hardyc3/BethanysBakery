package com.bethanysbakery.admin.feature.menus;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.notifications.RecipientPreviewActivity;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class BakeListActivity extends ComponentActivity {
    public static final String EXTRA_DATE = "bakeDate";

    private OrdersViewModel viewModel;
    private Button dateButton;
    private Button refreshButton;
    private TextView status;
    private TextView orderCount;
    private TextView reminderStatus;
    private Button reminderButton;
    private LinearLayout items;
    private String date;
    private boolean reminderPreviewPending;
    private String reminderMenuDateId;
    private OrdersViewModel.BakeListState lastBakeState;
    private OrdersViewModel.ReminderState lastReminderState;
    private String reminderStateDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bake_list);
        date = getIntent().getStringExtra(EXTRA_DATE);
        if (date == null) date = LocalDate.now(java.time.ZoneId.of("America/Denver")).toString();
        dateButton = findViewById(R.id.bakeListDate);
        refreshButton = findViewById(R.id.bakeListRefresh);
        status = findViewById(R.id.bakeListStatus);
        orderCount = findViewById(R.id.bakeOrderCount);
        reminderStatus = findViewById(R.id.bakeListReminderStatus);
        reminderButton = findViewById(R.id.bakeListReminder);
        items = findViewById(R.id.bakeItems);
        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        dateButton.setOnClickListener(v -> chooseDate());
        refreshButton.setOnClickListener(v -> viewModel.loadBakeList(date));
        reminderButton.setOnClickListener(v -> requestReminderPreview());
        viewModel.getBakeListState().observe(this, this::render);
        viewModel.getPreviewState().observe(this, this::renderReminderPreview);
        viewModel.getReminderState().observe(this, this::renderReminderState);
        viewModel.loadBakeList(date);
    }

    private void chooseDate() {
        LocalDate selected = LocalDate.parse(date);
        new DatePickerDialog(this, (picker, year, month, day) -> {
            date = LocalDate.of(year, month + 1, day).toString();
            viewModel.loadBakeList(date);
        }, selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth()).show();
    }

    private void render(OrdersViewModel.BakeListState state) {
        lastBakeState = state;
        date = state.date;
        dateButton.setText(formatDate(date));
        refreshButton.setEnabled(!state.loading);
        status.setText(state.error == null ? "" : errorText(state.error));
        items.removeAllViews();
        if (state.date != null && !state.date.equals(reminderStateDate)) {
            reminderStateDate = state.date;
            lastReminderState = null;
            reminderPreviewPending = false;
        }
        renderReminder();
        if (state.bakeList == null) return;
        orderCount.setText(getString(R.string.bake_order_count, state.bakeList.orderCount));
        if (state.bakeList.items == null || state.bakeList.items.isEmpty()) {
            addText(getString(R.string.empty_bake_list), 15, false);
            return;
        }
        for (OrderModels.BakeListItem item : state.bakeList.items) {
            addText(getString(R.string.bake_item_quantity, item.totalQuantity, item.itemName),
                    17, true);
            if (item.options != null) {
                for (OrderModels.BakeListOptionCount option : item.options) {
                    addText(getString(R.string.bake_option,
                            option.groupName + " \u00b7 " + option.optionName, option.count),
                            14, false);
                }
            }
        }
    }

    private void renderReminderState(OrdersViewModel.ReminderState state) {
        lastReminderState = state;
        renderReminder();
    }

    private void renderReminder() {
        OrdersViewModel.BakeListState bake = lastBakeState;
        OrdersViewModel.ReminderState reminder = lastReminderState;
        boolean sending = reminder != null && reminder.sending;
        MenuDate menuDate = bake == null ? null : bake.menuDate;
        boolean alreadySent = menuDate != null && menuDate.reminderSentAt != null;
        boolean available = menuDate != null && menuDate.isPublished() && !alreadySent;
        reminderButton.setEnabled(available && !sending && (bake == null || !bake.loading));

        if (sending) {
            reminderStatus.setText(R.string.reminder_sending);
            return;
        }
        if (reminder != null && reminder.error != null) {
            reminderStatus.setText(errorText(reminder.error));
            return;
        }
        if (alreadySent) {
            reminderStatus.setText(getString(R.string.reminder_already_sent,
                    MenuDateUtils.formatDenverDateTime(menuDate.reminderSentAt)));
            return;
        }
        if (reminder != null && reminder.message != null) {
            reminderStatus.setText(reminder.message);
            return;
        }
        if (menuDate == null) {
            reminderStatus.setText(R.string.reminder_not_available);
            return;
        }
        reminderStatus.setText(R.string.reminder_audience);
    }

    private void requestReminderPreview() {
        OrdersViewModel.BakeListState state = lastBakeState;
        if (state == null || state.menuDate == null || state.menuDate.reminderSentAt != null) {
            return;
        }
        reminderPreviewPending = true;
        reminderMenuDateId = state.menuDate.id;
        reminderStatus.setText(R.string.reminder_preview_loading);
        viewModel.preview("ORDER_REMINDER", "MENU_DATE", state.menuDate.id);
    }

    private void renderReminderPreview(OrdersViewModel.PreviewState result) {
        if (!reminderPreviewPending) return;
        if (result.loading) {
            reminderStatus.setText(R.string.reminder_preview_loading);
            return;
        }
        if (result.error != null) {
            reminderPreviewPending = false;
            reminderStatus.setText(R.string.reminder_preview_failed);
            return;
        }
        if (result.preview == null) return;
        reminderPreviewPending = false;
        reminderStatus.setText(R.string.reminder_audience);
        NotificationRecipientPreview preview = result.preview;
        RecipientChannelCounts counts = preview.channelCounts;
        StringBuilder message = new StringBuilder(getString(R.string.reminder_audience));
        message.append("\n\n").append(getString(R.string.reminder_count,
                preview.customerCount, counts == null ? 0 : counts.email,
                counts == null ? 0 : counts.sms));
        if (preview.asOf != null) {
            message.append("\n").append(getString(R.string.recipients_as_of_note,
                    MenuDateUtils.formatDenverDateTime(preview.asOf)));
        }
        String menuDateId = reminderMenuDateId;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.reminder_confirm_title)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.view_reminder_recipients, null)
                .setPositiveButton(R.string.send_reminder_now, (ignored, which) -> {
                    reminderStatus.setText(R.string.reminder_sending);
                    viewModel.sendReminder(menuDateId);
                })
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener(v -> startActivity(new android.content.Intent(this,
                        RecipientPreviewActivity.class)
                        .putExtra(RecipientPreviewActivity.EXTRA_EVENT_TYPE, "ORDER_REMINDER")
                        .putExtra(RecipientPreviewActivity.EXTRA_ENTITY_TYPE, "MENU_DATE")
                        .putExtra(RecipientPreviewActivity.EXTRA_ENTITY_ID, menuDateId))));
        dialog.show();
    }

    private void addText(String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setPadding(0, 8, 0, 8);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        items.addView(text);
    }

    private String formatDate(String value) {
        try {
            return DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
                    .format(LocalDate.parse(value)) + "  \u2304";
        } catch (RuntimeException ignored) {
            return value;
        }
    }

    private String errorText(ApiError error) {
        return error.getDetail() == null ? error.getTitle() : error.getDetail();
    }
}
