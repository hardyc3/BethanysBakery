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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.config.PublicConfig;
import com.bethanysbakery.admin.feature.menus.MenuEditorViewModel.EditorUiState;
import com.bethanysbakery.admin.feature.menus.MenuRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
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

    @Inject MenuRepository repository;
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
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu_editor);
        fetchPublicConfig();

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

        viewModel.getState().observe(this, this::render);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasCompletedFirstResume && viewModel != null && menuId != null) {
            viewModel.loadMenu(menuId);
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
        pickupAddress.setText(getString(R.string.pickup_address_label)
                + " " + getString(R.string.pickup_address_value));
        // Display first window values if present, else defaults
        if (date.pickupWindows != null && !date.pickupWindows.isEmpty()) {
            PickupWindow firstWindow = date.pickupWindows.get(0);
            PickupWindow lastWindow = date.pickupWindows.get(date.pickupWindows.size() - 1);
            pickupStarts.setText(formatTime(firstWindow.startAt));
            pickupEnds.setText(formatTime(lastWindow.endAt));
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

    private void fetchPublicConfig() {
        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
            ApiCallResult<PublicConfig> result = repository.getPublicConfig();
            if (result instanceof ApiCallResult.Success) {
                PublicConfig config = ((ApiCallResult.Success<PublicConfig>) result).getValue();
                if (config != null) {
                    final String address = config.pickupAddress;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                        if (pickupAddress != null && address != null && !address.isEmpty()) {
                            pickupAddress.setText(getString(R.string.pickup_address_label)
                                    + " " + address);
                        }
                    });
                }
            }
        });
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
        LocalTime now = LocalTime.now(MenuDateUtils.denver());
        TimePickerDialog dialog = new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            target.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
        }, now.getHour(), now.getMinute(), true);
        dialog.show();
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
            EditorUiState state = viewModel.getState().getValue();
            Integer reservedReduction = null;
            if (state != null && state.selectedDate != null) {
                for (PickupWindow window : state.selectedDate.pickupWindows) {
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
                                + " reserved orders. Server capacity will remain at the reserved amount.")
                        .setPositiveButton("Reduce",
                                (dialog, which) -> viewModel.savePickupWindows(windows))
                        .setNegativeButton("Keep current", null)
                        .show();
            } else {
                viewModel.savePickupWindows(windows);
            }
        } catch (Exception e) {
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
        if (text == null || text.isEmpty()) throw new IllegalArgumentException("empty time");
        return LocalTime.parse(text);
    }

    private String dayLabel(Offering offering) {
        if (selectedBakeDate != null) return MenuDateUtils.dayFullLabel(selectedBakeDate);
        return getString(R.string.this_day);
    }

}
