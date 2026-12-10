package com.bethanysbakery.admin.feature.menus;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.config.PublicConfig;
import com.bethanysbakery.admin.feature.menus.MenuEditorViewModel.EditorUiState;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.DateTimeException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Weekly menu editor: bake days, items summary, pickup/cutoff settings, publish with notification
 * recipient preview, and cancel flows. Launched either to edit an existing menu
 * (EXTRA_MENU_ID) or to create a new draft (EXTRA_CREATE_NEW).
 */
@AndroidEntryPoint
public final class MenuEditorActivity extends ComponentActivity {

    public static final String EXTRA_MENU_ID = "menuId";
    public static final String EXTRA_CREATE_NEW = "createNew";

    @Inject Executor background;
    @Inject AdminApi adminApi;
    private MenuEditorViewModel viewModel;

    private ScrollView scroll;
    private LinearLayout root;
    private TextView headerTitle;
    private TextView headerSubtitle;
    private TextView statusBadge;
    private LinearLayout dayChips;
    private Button addDayButton;
    private LinearLayout dayEditor; // shown when a day is selected
    private TextView selectedDayLabel;
    private LinearLayout itemsContainer;
    private LinearLayout pickupSection;
    private EditText pickupStarts;
    private EditText pickupEnds;
    private EditText slotLength;
    private EditText ordersPerSlot;
    private EditText ordersClose;
    private TextView pickupAddress;
    private Button applyPickupButton;
    private LinearLayout pickupWindowsContainer;
    private Button addPickupWindowButton;
    private Button saveDraftButton;
    private CheckBox notificationEnabled;
    private EditText notifyAt;
    private Button previewRecipientsButton;
    private TextView recipientChip;
    private Button viewRecipientsButton;
    private Button publishButton;
    private Button cancelMenuButton;
    private Button cancelDateButton;
    private TextView statusMessage;
    private TextView errorText;

    private LocalDate selectedBakeDate;
    private String menuId;
    private boolean hasCompletedFirstResume;
    private String publicPickupAddress;
    private ApiError publicConfigError;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu_editor);

        scroll = findViewById(R.id.scroll);
        root = findViewById(R.id.root);
        headerTitle = findViewById(R.id.headerTitle);
        headerSubtitle = findViewById(R.id.headerSubtitle);
        statusBadge = findViewById(R.id.statusBadge);
        dayChips = findViewById(R.id.dayChips);
        addDayButton = findViewById(R.id.addDayButton);
        dayEditor = findViewById(R.id.dayEditor);
        selectedDayLabel = findViewById(R.id.selectedDayLabel);
        itemsContainer = findViewById(R.id.itemsContainer);
        pickupSection = findViewById(R.id.pickupSection);
        pickupStarts = findViewById(R.id.pickupStarts);
        pickupEnds = findViewById(R.id.pickupEnds);
        slotLength = findViewById(R.id.slotLength);
        ordersPerSlot = findViewById(R.id.ordersPerSlot);
        ordersClose = findViewById(R.id.ordersClose);
        pickupAddress = findViewById(R.id.pickupAddress);
        pickupWindowsContainer = findViewById(R.id.pickupWindowsContainer);
        addPickupWindowButton = findViewById(R.id.addPickupWindowButton);
        saveDraftButton = findViewById(R.id.saveDraftButton);
        notificationEnabled = findViewById(R.id.notificationEnabled);
        notifyAt = findViewById(R.id.notifyAt);
        previewRecipientsButton = findViewById(R.id.previewRecipientsButton);
        recipientChip = findViewById(R.id.recipientChip);
        viewRecipientsButton = findViewById(R.id.viewRecipientsButton);
        publishButton = findViewById(R.id.publishButton);
        cancelMenuButton = findViewById(R.id.cancelMenuButton);
        cancelDateButton = findViewById(R.id.cancelDateButton);
        statusMessage = findViewById(R.id.statusMessage);
        errorText = findViewById(R.id.errorText);

        viewModel = new ViewModelProvider(this).get(MenuEditorViewModel.class);
        fetchPublicConfig();

        menuId = getIntent().getStringExtra(EXTRA_MENU_ID);
        boolean createNew = getIntent().getBooleanExtra(EXTRA_CREATE_NEW, false);

        if (createNew) {
            String title = getIntent().getStringExtra("title");
            if (TextUtils.isEmpty(title)) title = getString(R.string.new_menu_default_title);
            viewModel.createNewMenu(title);
        } else if (menuId != null) {
            viewModel.loadMenu(menuId);
        } else {
            viewModel.createNewMenu(getString(R.string.new_menu_default_title));
        }

        addDayButton.setOnClickListener(v -> pickBakeDate());
        saveDraftButton.setOnClickListener(v -> viewModel.saveDraft());
        notificationEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                viewModel.setNotificationEnabled(isChecked);
            }
        });
        previewRecipientsButton.setOnClickListener(v -> viewModel.previewRecipients());
        viewRecipientsButton.setOnClickListener(v -> openRecipientPreview());
        publishButton.setOnClickListener(v -> confirmPublish());
        cancelMenuButton.setOnClickListener(v -> confirmCancelMenu());
        cancelDateButton.setOnClickListener(v -> confirmCancelDate());

        pickupStarts.setOnClickListener(v -> pickTime(pickupStarts));
        pickupEnds.setOnClickListener(v -> pickTime(pickupEnds));
        // ordersClose is read-only: derived from pickup starts minus 12h (domain model §6).

        applyPickupButton = findViewById(R.id.applyPickup);
        applyPickupButton.setOnClickListener(v -> applyPickupSettings());
        addPickupWindowButton.setOnClickListener(v -> showPickupWindowEditor(null));

        viewModel.getState().observe(this, this::render);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasCompletedFirstResume && viewModel != null) {
            viewModel.reloadCurrentMenu();
        }
        hasCompletedFirstResume = true;
    }

    /* ---------- rendering ---------- */

    private void render(EditorUiState state) {
        errorText.setVisibility(View.GONE);
        statusMessage.setVisibility(View.GONE);

        showError(state.error, null, true);
        showError(state.saveError, "Save failed: ", false);
        showError(state.publishError, "Publish failed: ", false);
        showError(state.cancelError, "Cancel failed: ", false);
        if (publicConfigError != null && state.error == null && state.saveError == null
                && state.publishError == null && state.cancelError == null) {
            showError(publicConfigError, "Pickup address unavailable: ", true);
        }
        showStatus(state.saveMessage);

        Menu menu = state.menu;
        boolean hasMenu = menu != null;
        dayEditor.setVisibility(hasMenu && state.hasSelectedDate() ? View.VISIBLE : View.GONE);
        addDayButton.setEnabled(hasMenu && state.isDraft() && !state.saving);
        boolean draft = state.isDraft();
        boolean canEditPickup = draft && !state.saving;
        pickupStarts.setEnabled(canEditPickup);
        pickupEnds.setEnabled(canEditPickup);
        slotLength.setEnabled(canEditPickup);
        ordersPerSlot.setEnabled(canEditPickup);
        applyPickupButton.setEnabled(canEditPickup);
        publishButton.setEnabled(hasMenu && state.isDraft());
        cancelMenuButton.setEnabled(hasMenu && (state.isDraft() || state.isPublished()));
        boolean dateSelected = state.hasSelectedDate();
        cancelDateButton.setVisibility(dateSelected ? View.VISIBLE : View.GONE);
        cancelDateButton.setEnabled(dateSelected
                && (state.isDraft() || state.isPublished())
                && !state.selectedDate.isCancelled());

        if (!hasMenu) {
            headerTitle.setText(R.string.this_weeks_menu);
            headerSubtitle.setText("");
            statusBadge.setVisibility(View.GONE);
            return;
        }

        headerTitle.setText(menu.title == null || menu.title.isEmpty()
                ? getString(R.string.this_weeks_menu) : menu.title);
        String statusLabel = menu.isPublished() ? getString(R.string.status_live)
                : menu.isCancelled() ? getString(R.string.status_cancelled)
                : getString(R.string.status_draft);
        statusBadge.setText(statusLabel);
        statusBadge.setVisibility(View.VISIBLE);
        statusBadge.setSelected(menu.isPublished());

        boolean published = menu.isPublished();
        headerSubtitle.setText(published
                ? getString(R.string.subtitle_published)
                : getString(R.string.subtitle_draft));
        saveDraftButton.setEnabled(draft && !state.saving);

        renderDayChips(menu, state.selectedDate != null ? state.selectedDate.id : null);
        renderSelectedDay(state);
        renderPublish(state);
    }

    private void showError(ApiError error, String prefix, boolean includeDetail) {
        if (error == null) return;
        StringBuilder text = new StringBuilder();
        if (prefix != null) text.append(prefix);
        text.append(error.getTitle());
        if (includeDetail && error.getDetail() != null) {
            text.append(": ").append(error.getDetail());
        }
        errorText.setText(text);
        errorText.setVisibility(View.VISIBLE);
    }

    private void showStatus(CharSequence text) {
        if (text == null || text.length() == 0) return;
        statusMessage.setText(text);
        statusMessage.setVisibility(View.VISIBLE);
    }

    private void renderSelectedDay(EditorUiState state) {
        Menu menu = state.menu;
        if (menu == null || !state.hasSelectedDate()) {
            itemsContainer.removeAllViews();
            pickupSection.setVisibility(View.GONE);
            pickupWindowsContainer.removeAllViews();
            addPickupWindowButton.setVisibility(View.GONE);
            selectedDayLabel.setText("");
            return;
        }

        MenuDate date = state.selectedDate;
        selectedBakeDate = MenuDateUtils.parseLocalDate(date.bakeDate);
        selectedDayLabel.setText(MenuDateUtils.dayFullLabel(
                MenuDateUtils.parseLocalDate(date.bakeDate)));

        // Offerings (items)
        itemsContainer.removeAllViews();
        if (date.offerings == null || date.offerings.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(getString(R.string.no_items_yet));
            none.setTextSize(14);
            none.setPadding(0, 8, 0, 8);
            itemsContainer.addView(none);
        } else {
            for (Offering offering : date.offerings) {
                itemsContainer.addView(itemCard(offering, state.isDraft()));
            }
        }
        if (draftMenu()) {
            Button addOffering = new Button(this);
            addOffering.setText("Add or manage offerings");
            addOffering.setOnClickListener(v -> openManage(null));
            itemsContainer.addView(addOffering);
        }

        // Pickup section
        pickupSection.setVisibility(View.VISIBLE);
        renderPickupWindows(date, state.isDraft() && !state.saving);
        renderPickupAddress();
        // Display first window values if present, else defaults
        if (date.pickupWindows != null && !date.pickupWindows.isEmpty()) {
            PickupWindow firstWindow = date.pickupWindows.get(0);
            PickupWindow lastWindow = date.pickupWindows.get(date.pickupWindows.size() - 1);
            pickupStarts.setText(formatInputTime(firstWindow.startAt));
            pickupEnds.setText(formatInputTime(lastWindow.endAt));
            slotLength.setText(String.valueOf(
                    windowMinutes(firstWindow.startAt, firstWindow.endAt)));
            ordersPerSlot.setText(String.valueOf(
                    firstWindow.maxOrders == null ? 0 : firstWindow.maxOrders));
            if (firstWindow.orderCutoffAt != null) {
                ordersClose.setText(formatDateTime(firstWindow.orderCutoffAt));
            } else {
                ordersClose.setText(formatDateTime(
                        MenuDateUtils.orderCutoffAt(firstWindow.startAt)));
            }
        } else {
            pickupStarts.setText("");
            pickupEnds.setText("");
            slotLength.setText("");
            ordersPerSlot.setText("");
            ordersClose.setText("");
        }
    }

    private void renderPickupWindows(MenuDate date, boolean canEdit) {
        pickupWindowsContainer.removeAllViews();
        addPickupWindowButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        addPickupWindowButton.setEnabled(canEdit);
        if (date.pickupWindows == null) return;
        for (PickupWindow window : date.pickupWindows) {
            View row = LayoutInflater.from(this)
                    .inflate(R.layout.item_pickup_window, pickupWindowsContainer, false);
            TextView label = row.findViewById(R.id.pickupWindowLabel);
            TextView capacity = row.findViewById(R.id.pickupWindowCapacity);
            Button edit = row.findViewById(R.id.editPickupWindow);
            Button delete = row.findViewById(R.id.deletePickupWindow);
            int reserved = window.reservedOrders == null ? 0 : window.reservedOrders;
            int maxOrders = window.maxOrders == null ? 0 : window.maxOrders;
            int available = window.availableCapacity == null
                    ? Math.max(0, maxOrders - reserved) : window.availableCapacity;
            label.setText(window.label + " · " + formatTime(window.startAt)
                    + "–" + formatTime(window.endAt));
            capacity.setText(reserved + " reserved · " + available
                    + " available / " + maxOrders + " max");
            edit.setEnabled(canEdit);
            delete.setEnabled(canEdit);
            edit.setOnClickListener(v -> showPickupWindowEditor(window));
            delete.setOnClickListener(v -> confirmDeletePickupWindow(date, window));
            pickupWindowsContainer.addView(row);
        }
    }

    private void fetchPublicConfig() {
        viewModel.getPublicConfigState().observe(this, result -> {
            if (result instanceof ApiCallResult.Success) {
                PublicConfig config = ((ApiCallResult.Success<PublicConfig>) result).getValue();
                if (config != null && config.pickupAddress != null
                        && !config.pickupAddress.trim().isEmpty()) {
                    publicPickupAddress = config.pickupAddress;
                    publicConfigError = null;
                } else {
                    publicPickupAddress = getString(R.string.pickup_address_value);
                }
            } else {
                publicPickupAddress = getString(R.string.pickup_address_value);
                publicConfigError = ((ApiCallResult.Failure<PublicConfig>) result).getError();
            }
            renderPickupAddress();
            if (viewModel.getLastState() != null) render(viewModel.getLastState());
        });
        viewModel.loadPublicConfig();
    }

    private void renderPickupAddress() {
        if (pickupAddress == null) return;
        String address = publicPickupAddress == null
                ? getString(R.string.pickup_address_value) : publicPickupAddress;
        pickupAddress.setText(getString(R.string.pickup_address_label) + " " + address);
    }

    private void renderPublish(EditorUiState state) {
        boolean hasMenu = state.menu != null;
        boolean published = state.menu != null && state.menu.isPublished();
        boolean draft = state.menu != null && state.menu.isDraft();

        notificationEnabled.setEnabled(hasMenu && draft);
        notificationEnabled.setChecked(state.notificationEnabled);
        notifyAt.setEnabled(hasMenu && draft);
        notifyAt.setText(state.notifyAt == null ? "" : state.notifyAt);

        previewRecipientsButton.setEnabled(hasMenu && draft);
        viewRecipientsButton.setEnabled(state.recipientPreview != null);

        if (state.recipientPreview != null) {
            recipientChip.setVisibility(View.VISIBLE);
            recipientChip.setText(getString(R.string.recipients_will_be_notified,
                    state.recipientPreview.customerCount));
        } else {
            recipientChip.setVisibility(View.GONE);
        }

        publishButton.setVisibility(published ? View.GONE : View.VISIBLE);
        publishButton.setText(getString(R.string.publish_changes));
        publishButton.setEnabled(draft && !state.publishing);
        cancelMenuButton.setVisibility(published ? View.VISIBLE : View.GONE);
        cancelMenuButton.setText(getString(R.string.cancel_menu));
    }

    private View itemCard(Offering offering, boolean canEdit) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setPadding(16, 12, 16, 12);
        card.setBackgroundColor(getResources().getColor(R.color.bakery_cream));

        if (offering.photo != null && offering.photo.url != null
                && !offering.photo.url.trim().isEmpty()) {
            ImageView photo = new ImageView(this);
            photo.setAdjustViewBounds(true);
            photo.setMaxHeight(480);
            photo.setContentDescription((offering.name == null
                    ? getString(R.string.untitled_item) : offering.name) + " photo");
            RemoteImageLoader.load(photo, offering.photo, adminApi, background);
            card.addView(photo);
        }

        card.addView(text(offering.name == null || offering.name.isEmpty()
                ? getString(R.string.untitled_item) : offering.name, 16, null, true));

        if (offering.description != null && !offering.description.isEmpty()) {
            card.addView(text(offering.description, 13, 0xFF6B3F2A, false));
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setPadding(0, 8, 0, 0);
        row.addView(text(priceString(offering.priceCents), 14, null, false));
        row.addView(text("· bake limit "
                + (offering.quantityLimit == null ? "?" : offering.quantityLimit),
                14, 0xFF6B3F2A, false));

        int ordered = offering.reservedCount == null ? 0 : offering.reservedCount;
        int available = offering.availableQuantity();
        boolean soldOut = offering.isSoldOut();
        row.addView(text(ordered + " ordered · " + available + " still available"
                + (soldOut ? "  ·  SOLD OUT" : ""), 13,
                soldOut ? 0xFFB3261E : 0xFF2E7D32, false));
        card.addView(row);

        TextView soldOutNote = text(getString(R.string.sold_out_note,
                offering.quantityLimit == null ? 0 : offering.quantityLimit, dayLabel(offering)),
                12, 0xFF9C6B44, false);
        soldOutNote.setPadding(0, 4, 0, 0);
        card.addView(soldOutNote);

        if (canEdit) {
            TextView manage = text(getString(R.string.manage_more_items), 13, null, false);
            manage.setPadding(0, 8, 0, 0);
            manage.setClickable(true);
            manage.setFocusable(true);
            manage.setOnClickListener(v -> openManage(offering.id));
            card.addView(manage);
        }

        return card;
    }

    /** Build a styled TextView without repeating new/setText/setTextSize/setTextColor. */
    private TextView text(String text, float size, Integer color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        if (color != null) view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    /* ---------- actions ---------- */

    private void pickBakeDate() {
        LocalDate now = LocalDate.now(MenuDateUtils.denver());
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            LocalDate chosen = LocalDate.of(year, month + 1, dayOfMonth);
            if (chosen.isBefore(now)) {
                Toast.makeText(this, R.string.past_date_not_allowed, Toast.LENGTH_SHORT).show();
                return;
            }
            selectedBakeDate = chosen;
            viewModel.addBakingDay(chosen);
        }, now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth());
        dialog.show();
    }

    private void pickTime(EditText target) {
        LocalTime now;
        try {
            now = parseTime(target.getText().toString());
        } catch (DateTimeException e) {
            now = LocalTime.now(MenuDateUtils.denver());
        }
        TimePickerDialog dialog = new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            target.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
        }, now.getHour(), now.getMinute(), true);
        dialog.show();
    }

    private void showPickupWindowEditor(PickupWindow existing) {
        View form = LayoutInflater.from(this)
                .inflate(R.layout.dialog_pickup_window, null, false);
        EditText label = form.findViewById(R.id.pickupWindowName);
        EditText starts = form.findViewById(R.id.pickupWindowStart);
        EditText ends = form.findViewById(R.id.pickupWindowEnd);
        EditText maxOrders = form.findViewById(R.id.pickupWindowMaxOrders);
        if (existing != null) {
            label.setText(existing.label);
            starts.setText(formatInputTime(existing.startAt));
            ends.setText(formatInputTime(existing.endAt));
            maxOrders.setText(String.valueOf(existing.maxOrders));
        }
        starts.setOnClickListener(v -> pickTime(starts));
        ends.setOnClickListener(v -> pickTime(ends));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add pickup window" : "Edit pickup window")
                .setView(form)
                .setPositiveButton(existing == null ? "Add" : "Save", null)
                .setNegativeButton(getString(android.R.string.cancel), null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    try {
                        String windowLabel = label.getText().toString().trim();
                        LocalTime start = parseTime(starts.getText().toString());
                        LocalTime end = parseTime(ends.getText().toString());
                        int capacity = Integer.parseInt(maxOrders.getText().toString().trim());
                        if (windowLabel.isEmpty() || windowLabel.length() > 60 || capacity < 1
                                || !end.isAfter(start) || selectedBakeDate == null) {
                            Toast.makeText(this, R.string.invalid_pickup_settings,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        PickupWindowWrite write = new PickupWindowWrite(windowLabel,
                                MenuDateUtils.toUtcInstant(selectedBakeDate, start),
                                MenuDateUtils.toUtcInstant(selectedBakeDate, end), capacity);
                        dialog.dismiss();
                        savePickupWindow(existing, write);
                    } catch (NumberFormatException | DateTimeException e) {
                        Toast.makeText(this, R.string.invalid_pickup_settings,
                                Toast.LENGTH_SHORT).show();
                    }
                }));
        dialog.show();
    }

    private void savePickupWindow(PickupWindow existing, PickupWindowWrite write) {
        if (existing == null) {
            viewModel.addPickupWindow(write);
            return;
        }
        int reserved = existing.reservedOrders == null ? 0 : existing.reservedOrders;
        if (write.maxOrders != null && write.maxOrders < reserved) {
            new AlertDialog.Builder(this)
                    .setTitle("Reduce below reserved capacity?")
                    .setMessage(reserved + " orders are reserved. This window will have no "
                            + "available capacity until reservations fall below the new limit.")
                    .setPositiveButton("Reduce",
                            (dialog, which) -> viewModel.updatePickupWindow(existing.id, write))
                    .setNegativeButton("Keep current", null)
                    .show();
            return;
        }
        viewModel.updatePickupWindow(existing.id, write);
    }

    private void confirmDeletePickupWindow(MenuDate date, PickupWindow window) {
        int reserved = window.reservedOrders == null ? 0 : window.reservedOrders;
        boolean assigned = hasOfferingAssignment(date, window.id);
        if (reserved > 0 || assigned) {
            String reason = reserved > 0 && assigned
                    ? "This window has reserved orders and assigned offerings."
                    : reserved > 0 ? "This window has reserved orders."
                    : "An offering is assigned to this window.";
            new AlertDialog.Builder(this)
                    .setTitle("Window cannot be deleted")
                    .setMessage(reason + " Remove reservations or assignments before deleting it.")
                    .setPositiveButton(getString(android.R.string.ok), null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Delete pickup window?")
                .setMessage("Delete " + window.label + "?")
                .setPositiveButton("Delete",
                        (dialog, which) -> viewModel.removePickupWindow(window.id))
                .setNegativeButton(getString(android.R.string.cancel), null)
                .show();
    }

    private boolean hasOfferingAssignment(MenuDate date, String windowId) {
        if (windowId == null || date.offerings == null) return false;
        for (Offering offering : date.offerings) {
            if (offering.windowIds.contains(windowId)) return true;
        }
        return false;
    }

    private void applyPickupSettings() {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || !state.isDraft()) return;
        MenuDate date = state.selectedDate;
        if (date == null || selectedBakeDate == null) {
            Toast.makeText(this, R.string.select_a_day_first, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            LocalTime starts = parseTime(pickupStarts.getText().toString());
            LocalTime ends = parseTime(pickupEnds.getText().toString());
            int slot = Integer.parseInt(slotLength.getText().toString());
            int perSlot = Integer.parseInt(ordersPerSlot.getText().toString());
            java.util.List<PickupWindowWrite> windows = MenuDateUtils.deriveWindows(
                    selectedBakeDate, starts, ends, slot, perSlot);
            if (windows.isEmpty()) {
                Toast.makeText(this, R.string.invalid_pickup_settings, Toast.LENGTH_SHORT).show();
                return;
            }
            Integer reservedReduction = null;
            if (state.selectedDate.pickupWindows.size() > windows.size()) {
                for (int i = windows.size(); i < state.selectedDate.pickupWindows.size(); i++) {
                    PickupWindow removed = state.selectedDate.pickupWindows.get(i);
                    if ((removed.reservedOrders != null && removed.reservedOrders > 0)
                            || hasOfferingAssignment(state.selectedDate, removed.id)) {
                        confirmDeletePickupWindow(state.selectedDate, removed);
                        return;
                    }
                }
            }
            if (state.selectedDate != null) {
                int retained = Math.min(windows.size(), state.selectedDate.pickupWindows.size());
                for (int i = 0; i < retained; i++) {
                    PickupWindow window = state.selectedDate.pickupWindows.get(i);
                    int reserved = window.reservedOrders == null ? 0 : window.reservedOrders;
                    if (reserved > 0 && perSlot < reserved) {
                        reservedReduction = reserved;
                        break;
                    }
                }
            }
            if (state != null && state.selectedDate != null
                    && state.selectedDate.pickupWindows.size() > windows.size()) {
                new AlertDialog.Builder(this)
                        .setTitle("Remove pickup windows?")
                        .setMessage(reservedReduction == null
                                ? "Applying these settings will remove excess pickup windows."
                                : "Capacity will fall below " + reservedReduction
                                + " reserved orders. Excess pickup windows will also be removed.")
                        .setPositiveButton("Apply",
                                (dialog, which) -> viewModel.savePickupWindows(windows))
                        .setNegativeButton("Keep current", null)
                        .show();
            } else if (reservedReduction != null) {
                new AlertDialog.Builder(this)
                        .setTitle("Reduce below reserved capacity?")
                        .setMessage("Capacity will fall below " + reservedReduction
                                + " reserved orders. Available capacity will be zero until "
                                + "reservations fall below the new limit.")
                        .setPositiveButton("Reduce",
                                (dialog, which) -> viewModel.savePickupWindows(windows))
                        .setNegativeButton("Keep current", null)
                        .show();
            } else {
                viewModel.savePickupWindows(windows);
            }
        } catch (NumberFormatException | DateTimeException e) {
            Toast.makeText(this, R.string.invalid_pickup_settings, Toast.LENGTH_SHORT).show();
        }
    }

    private void openManage(String offeringId) {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || state.menu == null || state.selectedDate == null) return;
        Intent intent = new Intent(this, OfferingActivity.class);
        intent.putExtra("menuId", state.menu.id);
        intent.putExtra("menuDateId", state.selectedDate.id);
        if (offeringId != null) intent.putExtra("offeringId", offeringId);
        startActivity(intent);
    }

    private boolean draftMenu() {
        EditorUiState state = viewModel.getState().getValue();
        return state != null && state.menu != null && state.menu.isDraft();
    }

    private void openRecipientPreview() {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || state.recipientPreview == null) return;
        Intent intent = new Intent(this, RecipientPreviewActivity.class);
        intent.putExtra("preview", state.recipientPreview);
        startActivity(intent);
    }

    private void confirmPublish() {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || state.menu == null) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.publish_menu_title))
                .setMessage(getString(R.string.publish_menu_body,
                        state.notificationEnabled ? getString(R.string.notify_on)
                                : getString(R.string.notify_off)))
                .setPositiveButton(getString(R.string.publish_changes), (d, w) -> viewModel.publish())
                .setNegativeButton(getString(android.R.string.cancel), null)
                .show();
    }

    private void confirmCancelMenu() {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || state.menu == null) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.cancel_menu_title))
                .setMessage(getString(R.string.cancel_menu_body))
                .setPositiveButton(getString(R.string.cancel_menu), (d, w) ->
                        askCancelReason(viewModel::cancelMenu))
                .setNegativeButton(getString(android.R.string.cancel), null)
                .show();
    }

    private void confirmCancelDate() {
        EditorUiState state = viewModel.getState().getValue();
        if (state == null || !state.hasSelectedDate()) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.cancel_date_title))
                .setMessage(getString(R.string.cancel_date_body))
                .setPositiveButton(getString(R.string.cancel_menu), (d, w) ->
                        askCancelReason(viewModel::cancelSelectedDate))
                .setNegativeButton(getString(android.R.string.cancel), null)
                .show();
    }

    /** Prompt for an optional cancellation reason, then invoke the supplied cancel action. */
    private void askCancelReason(Consumer<String> onConfirmed) {
        View prompt = LayoutInflater.from(this).inflate(
                R.layout.dialog_cancel_reason, null, false);
        EditText reason = prompt.findViewById(R.id.cancelReason);
        new AlertDialog.Builder(this)
                .setView(prompt)
                .setPositiveButton(getString(R.string.cancel_confirm), (d2, w2) -> {
                    String reasonText = reason.getText().toString().trim();
                    onConfirmed.accept(reasonText.isEmpty() ? null : reasonText);
                })
                .setNegativeButton(getString(android.R.string.cancel), null)
                .show();
    }

    /* ---------- formatting helpers ---------- */

    private void renderDayChips(Menu menu, String selectedId) {
        dayChips.removeAllViews();
        if (menu == null || menu.dates == null) return;
        for (MenuDate date : menu.dates) {
            Button chip = new Button(this);
            LocalDate d = MenuDateUtils.parseLocalDate(date.bakeDate);
            chip.setText(d == null ? date.bakeDate : MenuDateUtils.dayChipLabel(d));
            chip.setSelected(selectedId != null && selectedId.equals(date.id));
            chip.setOnClickListener(v -> {
                viewModel.selectDate(date.id);
                selectedBakeDate = d;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 8, 0);
            chip.setLayoutParams(lp);
            dayChips.addView(chip);
        }
    }

    private String priceString(Integer cents) {
        if (cents == null) return "$—";
        return String.format(Locale.ROOT, "$%.2f", cents / 100.0);
    }

    private String formatTime(String utcInstant) {
        if (utcInstant == null) return "";
        try {
            return MenuDateUtils.toDenverLocal(utcInstant).toLocalTime()
                    .format(DateTimeFormatter.ofPattern("h:mm a"));
        } catch (Exception e) {
            return utcInstant;
        }
    }

    private String formatInputTime(String utcInstant) {
        if (utcInstant == null) return "";
        try {
            return MenuDateUtils.toDenverLocal(utcInstant).toLocalTime()
                    .format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            return "";
        }
    }

    private String formatDateTime(String utcInstant) {
        if (utcInstant == null) return "";
        try {
            java.time.LocalDateTime ldt = MenuDateUtils.toDenverLocal(utcInstant);
            return ldt.toLocalDate().format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                    + " · " + ldt.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a"));
        } catch (Exception e) {
            return utcInstant;
        }
    }

    private long windowMinutes(String startAt, String endAt) {
        if (startAt == null || endAt == null) return 0;
        try {
            java.time.LocalDateTime s = MenuDateUtils.toDenverLocal(startAt);
            java.time.LocalDateTime e = MenuDateUtils.toDenverLocal(endAt);
            return java.time.Duration.between(s, e).toMinutes();
        } catch (Exception e) {
            return 0;
        }
    }

    private LocalTime parseTime(String text) {
        if (text == null || text.isEmpty()) {
            throw new java.time.format.DateTimeParseException("empty time",
                    text == null ? "" : text, 0);
        }
        return LocalTime.parse(text);
    }

    private String dayLabel(Offering offering) {
        if (selectedBakeDate != null) return MenuDateUtils.dayFullLabel(selectedBakeDate);
        return getString(R.string.this_day);
    }

}
