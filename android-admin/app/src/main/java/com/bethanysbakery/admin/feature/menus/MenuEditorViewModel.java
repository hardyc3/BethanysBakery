package com.bethanysbakery.admin.feature.menus;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.config.PublicConfig;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * View model for the weekly menu editor.
 *
 * Holds the in-progress menu (dates, pickup windows, offerings) and coordinates publish/cancel
 * flows. The server is the source of truth: draft edits are sent explicitly via updateMenu/update
 * menu-date endpoints, and publish/cancel are server-validated. No optimistic mutations of status
 * or counts.
 */
@HiltViewModel
public final class MenuEditorViewModel extends ViewModel {

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return r -> new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    public static final class EditorUiState {
        public final Menu menu;
        public final MenuDate selectedDate;
        public final boolean loading;
        public final ApiError error;
        public final boolean saving;
        public final ApiError saveError;
        public final String saveMessage;
        public final boolean notificationEnabled;
        public final String notifyAt;
        public final boolean publishing;
        public final ApiError publishError;
        public final NotificationRecipientPreview recipientPreview;
        public final boolean previewLoading;
        public final ApiError previewError;
        public final boolean cancelling;
        public final ApiError cancelError;

        public EditorUiState(Menu menu, MenuDate selectedDate, boolean loading, ApiError error,
                             boolean saving, ApiError saveError, String saveMessage,
                             boolean notificationEnabled, String notifyAt, boolean publishing,
                             ApiError publishError, NotificationRecipientPreview recipientPreview,
                             boolean previewLoading, ApiError previewError, boolean cancelling,
                             ApiError cancelError) {
            this.menu = menu;
            this.selectedDate = selectedDate;
            this.loading = loading;
            this.error = error;
            this.saving = saving;
            this.saveError = saveError;
            this.saveMessage = saveMessage;
            this.notificationEnabled = notificationEnabled;
            this.notifyAt = notifyAt;
            this.publishing = publishing;
            this.publishError = publishError;
            this.recipientPreview = recipientPreview;
            this.previewLoading = previewLoading;
            this.previewError = previewError;
            this.cancelling = cancelling;
            this.cancelError = cancelError;
        }

        public List<Offering> offeringsForSelectedDate() {
            if (selectedDate == null) return Collections.emptyList();
            return selectedDate.offerings;
        }

        public List<PickupWindow> windowsForSelectedDate() {
            if (selectedDate == null) return Collections.emptyList();
            return selectedDate.pickupWindows;
        }

        public boolean hasSelectedDate() {
            return selectedDate != null;
        }

        public boolean isDraft() {
            return menu != null && menu.isDraft();
        }

        public boolean isPublished() {
            return menu != null && menu.isPublished();
        }

        public boolean isCancelled() {
            return menu != null && menu.isCancelled();
        }
    }

    public static final class CancelPreviewState {
        public final NotificationRecipientPreview preview;
        public final ApiError error;
        public final boolean loading;
        public final boolean forDate;
        public final String entityId;

        CancelPreviewState(NotificationRecipientPreview preview, ApiError error,
                           boolean loading, boolean forDate, String entityId) {
            this.preview = preview;
            this.error = error;
            this.loading = loading;
            this.forDate = forDate;
            this.entityId = entityId;
        }
    }

    private final MenuRepository repository;
    private final Executor background;
    private final UiPoster ui;

    private Menu menu;
    private String selectedMenuDateId;

    private boolean notificationEnabled = true;
    private String notifyAt;

    private static final EditorUiState INITIAL_STATE = new EditorUiState(
            null, null, false, null, false, null, null, true, null, false, null, null, false, null,
            false, null);

    private final MutableLiveData<EditorUiState> state = new MutableLiveData<>(INITIAL_STATE);
    private final MutableLiveData<ApiCallResult<PublicConfig>> publicConfig = new MutableLiveData<>();
    private final MutableLiveData<CancelPreviewState> cancelPreview = new MutableLiveData<>(
            new CancelPreviewState(null, null, false, false, null));
    private EditorUiState lastState = INITIAL_STATE;
    private CancelPreviewState lastCancelPreview =
            new CancelPreviewState(null, null, false, false, null);
    private ApiCallResult<PublicConfig> lastPublicConfig;

    @Inject
    public MenuEditorViewModel(MenuRepository repository, Executor background) {
        this(repository, background, UiPoster.main());
    }

    public MenuEditorViewModel(MenuRepository repository, Executor background, UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<EditorUiState> getState() {
        return state;
    }

    public LiveData<ApiCallResult<PublicConfig>> getPublicConfigState() {
        return publicConfig;
    }

    @NonNull
    public LiveData<CancelPreviewState> getCancelPreviewState() {
        return cancelPreview;
    }

    public CancelPreviewState getLastCancelPreview() {
        return lastCancelPreview;
    }

    public ApiCallResult<PublicConfig> getLastPublicConfig() {
        return lastPublicConfig;
    }

    public void loadPublicConfig() {
        background.execute(() -> {
            ApiCallResult<PublicConfig> result = repository.getPublicConfig();
            ui.post(() -> {
                lastPublicConfig = result;
                try {
                    publicConfig.postValue(result);
                } catch (Throwable ignored) {
                    // Plain JVM unit tests may not provide a main looper.
                }
            });
        });
    }

    public boolean isNotificationEnabled() {
        return notificationEnabled;
    }

    public String getNotifyAt() {
        return notifyAt;
    }

    /* ---------- Load / create ---------- */

    public void loadMenu(String menuId) {
        setState(new EditorUiState(menu, selectedDate(menu), true, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<Menu> result = repository.getMenu(menuId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    Menu loaded = ((ApiCallResult.Success<Menu>) result).getValue();
                    this.menu = loaded;
                    notificationEnabled = loaded.notificationEnabled == null
                            || loaded.notificationEnabled;
                    notifyAt = loaded.notifyAt;
                    if (selectedMenuDateId == null && !loaded.dates.isEmpty()) {
                        selectedMenuDateId = loaded.dates.get(0).id;
                    }
                    setState(buildState(false, null, null));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), null));
                }
            });
        });
    }

    public void reloadCurrentMenu() {
        if (menu != null && menu.id != null) loadMenu(menu.id);
    }

    /** Start a brand-new draft menu with the given title. */
    public void createNewMenu(String title) {
        setState(new EditorUiState(menu, null, true, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<Menu> result = repository.createMenu(new MenuWrite(title, null));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    this.menu = ((ApiCallResult.Success<Menu>) result).getValue();
                    setState(buildState(false, null,
                            "Draft menu created \u2014 add a baking day to begin."));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), null));
                }
            });
        });
    }

    public void setMenuTitle(String title) {
        if (menu == null) return;
        Menu updated = new Menu(menu.id, title, menu.notes, menu.status, menu.notificationEnabled,
                menu.notifyAt, menu.notifySentAt, menu.publishedAt, menu.cancelledAt,
                menu.cancellationReason, menu.dates, menu.version, menu.createdAt, menu.updatedAt);
        this.menu = updated;
        setState(buildState(false, null, null));
    }

    /* ---------- Day selection ---------- */

    public void selectDate(String menuDateId) {
        this.selectedMenuDateId = menuDateId;
        setState(buildState(false, null, null));
    }

    public MenuDate selectedDate() {
        if (menu == null) return null;
        for (MenuDate date : menu.dates) {
            if (date.id.equals(selectedMenuDateId)) return date;
        }
        return null;
    }

    /* ---------- Baking days ---------- */

    public void addBakingDay(java.time.LocalDate bakeDate) {
        if (menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), true, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<MenuDate> result =
                    repository.addMenuDate(menu.id, new MenuDateWrite(
                            MenuDateUtils.bakeDate(bakeDate)));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    MenuDate added = ((ApiCallResult.Success<MenuDate>) result).getValue();
                    List<MenuDate> next = new ArrayList<>(menu.dates);
                    next.add(added);
                    Menu updated = new Menu(menu.id, menu.title, menu.notes, menu.status,
                            menu.notificationEnabled, menu.notifyAt, menu.notifySentAt,
                            menu.publishedAt, menu.cancelledAt, menu.cancellationReason, next,
                            menu.version, menu.createdAt, menu.updatedAt);
                    this.menu = updated;
                    this.selectedMenuDateId = added.id;
                    setState(buildState(false, null,
                            "Baking day added \u2014 set pickup & cutoff, then add items."));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<MenuDate>) result).getError(), null));
                }
            });
        });
    }

    /* ---------- Pickup windows ---------- */

    public void addPickupWindow(PickupWindowWrite window) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<PickupWindow> result = repository.createPickupWindow(date.id, window);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    PickupWindow created = ((ApiCallResult.Success<PickupWindow>) result).getValue();
                    List<PickupWindow> next = new ArrayList<>(date.pickupWindows);
                    next.add(created != null ? created
                            : new PickupWindow(null, date.id, window.label, window.startAt,
                                    window.endAt, window.maxOrders, 0, null, null, "ACTIVE", null));
                    applyWindows(date.id, next);
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                            ((ApiCallResult.Failure<PickupWindow>) result).getError(), null,
                            notificationEnabled, notifyAt, false, null, null, false,
                            null, false, null));
                }
            });
        });
    }

    public void updatePickupWindow(String windowId, PickupWindowWrite window) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<PickupWindow> result =
                    repository.updatePickupWindow(windowId, window);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    PickupWindow updated = ((ApiCallResult.Success<PickupWindow>) result).getValue();
                    List<PickupWindow> next = new ArrayList<>(date.pickupWindows);
                    for (int i = 0; i < next.size(); i++) {
                        if (next.get(i).id != null && next.get(i).id.equals(windowId)) {
                            next.set(i, updated != null ? updated : next.get(i));
                            break;
                        }
                    }
                    applyWindows(date.id, next);
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                            ((ApiCallResult.Failure<PickupWindow>) result).getError(), null,
                            notificationEnabled, notifyAt, false, null, null, false,
                            null, false, null));
                }
            });
        });
    }

    public void removePickupWindow(String windowId) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        PickupWindow existing = null;
        for (PickupWindow w : date.pickupWindows) {
            if (w.id != null && w.id.equals(windowId)) {
                existing = w;
                break;
            }
        }
        if (existing == null) return;
        if (hasReservedOrders(existing) || isWindowAssigned(date, windowId)) {
            setWindowRemovalError();
            return;
        }
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<Void> result = repository.deletePickupWindow(windowId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    List<PickupWindow> next = new ArrayList<>(date.pickupWindows);
                    next.removeIf(w -> w.id != null && w.id.equals(windowId));
                    applyWindows(date.id, next);
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                            ((ApiCallResult.Failure<Void>) result).getError(), null,
                            notificationEnabled, notifyAt, false, null, null, false,
                            null, false, null));
                }
            });
        });
    }

    public void savePickupWindows(List<PickupWindowWrite> desiredWindows) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()
                || desiredWindows == null || desiredWindows.isEmpty()) return;
        if (hasBlockedWindowRemoval(date, desiredWindows.size())) {
            setWindowRemovalError();
            return;
        }
        Menu menuAtStart = menu;
        String menuId = menu.id;
        String menuDateId = date.id;
        List<PickupWindow> existing = new ArrayList<>(date.pickupWindows);
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            PickupWindowReconciliation reconciliation =
                    reconcilePickupWindows(menuDateId, existing, desiredWindows);
            if (reconciliation.failure != null) {
                ApiCallResult<Menu> refreshed = repository.getMenu(menuId);
                Menu currentMenu = refreshed instanceof ApiCallResult.Success
                        ? ((ApiCallResult.Success<Menu>) refreshed).getValue() : menuAtStart;
                ApiError finalFailure = reconciliation.failure;
                ui.post(() -> {
                    menu = currentMenu;
                    setState(new EditorUiState(menu, selectedDate(menu), false, finalFailure,
                            false, null, null, notificationEnabled, notifyAt, false, null,
                            null, false, null, false, null));
                });
                return;
            }
            ui.post(() -> applyWindows(menuDateId, reconciliation.saved));
        });
    }

    private boolean hasBlockedWindowRemoval(MenuDate date, int desiredCount) {
        List<PickupWindow> windows = date.pickupWindows;
        for (int i = desiredCount; i < windows.size(); i++) {
            PickupWindow window = windows.get(i);
            if (hasReservedOrders(window) || isWindowAssigned(date, window.id)) return true;
        }
        return false;
    }

    private boolean hasReservedOrders(PickupWindow window) {
        return window.reservedOrders != null && window.reservedOrders > 0;
    }

    private boolean isWindowAssigned(MenuDate date, String windowId) {
        if (windowId == null || date.offerings == null) return false;
        for (Offering offering : date.offerings) {
            if (offering.windowIds.contains(windowId)) return true;
        }
        return false;
    }

    private void setWindowRemovalError() {
        ApiError error = new ApiError("WINDOW_IN_USE", 409,
                "Pickup window has reserved orders or offering assignments and cannot be removed.");
        setState(new EditorUiState(menu, selectedDate(menu), false, error, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false, null));
    }

    private PickupWindowReconciliation reconcilePickupWindows(
            String menuDateId,
            List<PickupWindow> existing,
            List<PickupWindowWrite> desiredWindows) {
        List<PickupWindow> saved = new ArrayList<>();
        int sharedCount = Math.min(existing.size(), desiredWindows.size());

        for (int i = 0; i < sharedCount; i++) {
            PickupWindow current = existing.get(i);
            PickupWindowWrite desired = desiredWindows.get(i);
            if (current.id == null) {
                return new PickupWindowReconciliation(saved,
                        missingPickupWindowIdentifier());
            }
            if (sameWindow(current, desired)) {
                saved.add(current);
                continue;
            }
            ApiCallResult<PickupWindow> result =
                    repository.updatePickupWindow(current.id, desired);
            if (result instanceof ApiCallResult.Success) {
                saved.add(((ApiCallResult.Success<PickupWindow>) result).getValue());
            } else {
                return new PickupWindowReconciliation(saved,
                        ((ApiCallResult.Failure<PickupWindow>) result).getError());
            }
        }

        for (int i = sharedCount; i < desiredWindows.size(); i++) {
            ApiCallResult<PickupWindow> result =
                    repository.createPickupWindow(menuDateId, desiredWindows.get(i));
            if (result instanceof ApiCallResult.Success) {
                saved.add(((ApiCallResult.Success<PickupWindow>) result).getValue());
            } else {
                return new PickupWindowReconciliation(saved,
                        ((ApiCallResult.Failure<PickupWindow>) result).getError());
            }
        }

        for (int i = desiredWindows.size(); i < existing.size(); i++) {
            String windowId = existing.get(i).id;
            if (windowId == null) {
                return new PickupWindowReconciliation(saved,
                        missingPickupWindowIdentifier());
            }
            ApiCallResult<Void> result = repository.deletePickupWindow(windowId);
            if (!(result instanceof ApiCallResult.Success)) {
                return new PickupWindowReconciliation(saved,
                        ((ApiCallResult.Failure<Void>) result).getError());
            }
        }
        return new PickupWindowReconciliation(saved, null);
    }

    private ApiError missingPickupWindowIdentifier() {
        return new ApiError("INVALID_STATE", 409,
                "Pickup window is missing an identifier.");
    }

    private boolean sameWindow(PickupWindow current, PickupWindowWrite desired) {
        return Objects.equals(current.label, desired.label)
                && Objects.equals(current.startAt, desired.startAt)
                && Objects.equals(current.endAt, desired.endAt)
                && Objects.equals(current.maxOrders, desired.maxOrders);
    }

    private void applyWindows(String menuDateId, List<PickupWindow> windows) {
        if (menu == null) return;
        List<MenuDate> nextDates = new ArrayList<>(menu.dates);
        boolean found = false;
        for (int i = 0; i < nextDates.size(); i++) {
            MenuDate date = nextDates.get(i);
            if (menuDateId.equals(date.id)) {
                MenuDate nextDate = new MenuDate(date.id, date.menuId, date.bakeDate, date.status,
                        date.reminderSentAt, date.cancelledAt, date.cancellationReason, windows,
                        date.offerings, date.version);
                nextDates.set(i, nextDate);
                found = true;
                break;
            }
        }
        if (!found) return;
        Menu nextMenu = new Menu(menu.id, menu.title, menu.notes, menu.status,
                menu.notificationEnabled, menu.notifyAt, menu.notifySentAt,
                menu.publishedAt, menu.cancelledAt, menu.cancellationReason, nextDates,
                menu.version, menu.createdAt, menu.updatedAt);
        this.menu = nextMenu;
        setState(buildState(false, null, "Pickup settings updated."));
    }

    /* ---------- Offerings ---------- */

    public void getOffering(String offeringId) {
        if (menu == null) return;
        setState(buildState(true, null, null));
        background.execute(() -> {
            ApiCallResult<Offering> result = repository.getOffering(offeringId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    applyOffering(((ApiCallResult.Success<Offering>) result).getValue());
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Offering>) result).getError(), null));
                }
            });
        });
    }

    public void createOffering(OfferingWrite offering) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        List<String> errors = OfferingValidator.validationErrors(offering);
        if (!errors.isEmpty()) {
            setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                    new ApiError("VALIDATION_ERROR", 400, "Fix offering validation errors",
                            String.join("; ", errors)), null, notificationEnabled, notifyAt,
                    false, null, null, false, null, false, null));
            return;
        }
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false, null));
        background.execute(() -> {
            ApiCallResult<Offering> result = repository.createOffering(date.id, offering);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    Offering created = ((ApiCallResult.Success<Offering>) result).getValue();
                    applyOffering(created);
                    setState(buildState(false, null, "Offering saved."));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Offering>) result).getError(),
                            null));
                }
            });
        });
    }

    public void updateOffering(String offeringId, OfferingWrite offering) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        List<String> errors = OfferingValidator.validationErrors(offering);
        if (!errors.isEmpty()) {
            setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                    new ApiError("VALIDATION_ERROR", 400, "Fix offering validation errors",
                            String.join("; ", errors)), null, notificationEnabled, notifyAt,
                    false, null, null, false, null, false, null));
            return;
        }
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false, null));
        background.execute(() -> {
            ApiCallResult<Offering> result = repository.updateOffering(offeringId, offering);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    applyOffering(((ApiCallResult.Success<Offering>) result).getValue());
                    setState(buildState(false, null, "Offering saved."));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Offering>) result).getError(), null));
                }
            });
        });
    }

    public void cancelOffering(String offeringId) {
        MenuDate date = selectedDate();
        if (date == null || menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false, null));
        background.execute(() -> {
            ApiCallResult<Void> result = repository.cancelOffering(offeringId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    removeOffering(date.id, offeringId);
                    setState(buildState(false, null, "Offering cancelled."));
                } else {
                    setState(buildState(false,
                            ((ApiCallResult.Failure<Void>) result).getError(), null));
                }
            });
        });
    }

    private void applyOffering(Offering offering) {
        if (menu == null || offering == null) return;
        List<MenuDate> nextDates = new ArrayList<>(menu.dates);
        for (int i = 0; i < nextDates.size(); i++) {
            MenuDate date = nextDates.get(i);
            if (!Objects.equals(date.id, offering.menuDateId)) continue;
            List<Offering> nextOfferings = new ArrayList<>();
            boolean replaced = false;
            for (Offering existing : date.offerings) {
                if (Objects.equals(existing.id, offering.id)) {
                    nextOfferings.add(offering);
                    replaced = true;
                } else {
                    nextOfferings.add(existing);
                }
            }
            if (!replaced) nextOfferings.add(offering);
            nextDates.set(i, new MenuDate(date.id, date.menuId, date.bakeDate, date.status,
                    date.reminderSentAt, date.cancelledAt, date.cancellationReason,
                    date.pickupWindows, nextOfferings, date.version));
            break;
        }
        Menu nextMenu = new Menu(menu.id, menu.title, menu.notes, menu.status,
                menu.notificationEnabled, menu.notifyAt, menu.notifySentAt,
                menu.publishedAt, menu.cancelledAt, menu.cancellationReason, nextDates,
                menu.version, menu.createdAt, menu.updatedAt);
        this.menu = nextMenu;
    }

    private void removeOffering(String menuDateId, String offeringId) {
        if (menu == null) return;
        List<MenuDate> nextDates = new ArrayList<>(menu.dates);
        for (int i = 0; i < nextDates.size(); i++) {
            MenuDate date = nextDates.get(i);
            if (!Objects.equals(date.id, menuDateId)) continue;
            List<Offering> nextOfferings = new ArrayList<>(date.offerings);
            nextOfferings.removeIf(offering -> Objects.equals(offering.id, offeringId));
            nextDates.set(i, new MenuDate(date.id, date.menuId, date.bakeDate, date.status,
                    date.reminderSentAt, date.cancelledAt, date.cancellationReason,
                    date.pickupWindows, nextOfferings, date.version));
            break;
        }
        Menu nextMenu = new Menu(menu.id, menu.title, menu.notes, menu.status,
                menu.notificationEnabled, menu.notifyAt, menu.notifySentAt,
                menu.publishedAt, menu.cancelledAt, menu.cancellationReason, nextDates,
                menu.version, menu.createdAt, menu.updatedAt);
        this.menu = nextMenu;
    }

    /* ---------- Draft save ---------- */

    public void saveDraft() {
        if (menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, true, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<Menu> result = repository.updateMenu(menu.id,
                    new MenuWrite(menu.title, menu.notes));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    this.menu = ((ApiCallResult.Success<Menu>) result).getValue();
                    setState(new EditorUiState(this.menu, selectedDate(this.menu), false,
                            null, false, null, "Draft saved.", notificationEnabled, notifyAt,
                            false, null, null, false, null, false, null));
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), null,
                            notificationEnabled, notifyAt, false, null, null,
                            false, null, false, null));
                }
            });
        });
    }

    /* ---------- Notification / publish ---------- */

    public void setNotificationEnabled(boolean enabled) {
        this.notificationEnabled = enabled;
        setState(buildState(false, null, null));
    }

    public void setNotifyAt(String notifyAt) {
        this.notifyAt = notifyAt;
        setState(buildState(false, null, null));
    }

    public void previewRecipients() {
        if (menu == null) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, true, null, false, null));
        background.execute(() -> {
            ApiCallResult<NotificationRecipientPreview> result =
                    repository.previewNotificationRecipients(
                            new NotificationRecipientPreviewRequest("MENU_PUBLISHED", "MENU",
                                    menu.id));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    setState(new EditorUiState(menu, selectedDate(menu), false, null, false,
                            null, null, notificationEnabled, notifyAt, false, null,
                            ((ApiCallResult.Success<NotificationRecipientPreview>) result)
                                    .getValue(), false, null, false, null));
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false,
                            ((ApiCallResult.Failure<NotificationRecipientPreview>) result)
                                    .getError(), false, null, null, notificationEnabled, notifyAt,
                            false, null, null, false,
                            ((ApiCallResult.Failure<NotificationRecipientPreview>) result)
                                    .getError(), false, null));
                }
            });
        });
    }

    public void previewMenuCancellation() {
        if (menu == null || menu.id == null) return;
        loadCancellationPreview("MENU", menu.id, false);
    }

    public void previewSelectedDateCancellation() {
        MenuDate date = selectedDate();
        if (date == null) return;
        loadCancellationPreview("MENU_DATE", date.id, true);
    }

    /** The confirmation dialog consumes the preview so rotation does not reopen it. */
    public void consumeCancellationPreview() {
        setCancelPreview(new CancelPreviewState(null, null, false, false, null));
    }

    private void loadCancellationPreview(String entityType, String entityId, boolean forDate) {
        setCancelPreview(new CancelPreviewState(null, null, true, forDate, entityId));
        NotificationRecipientPreviewRequest request = new NotificationRecipientPreviewRequest(
                "MENU_CANCELLED", entityType, entityId);
        background.execute(() -> {
            ApiCallResult<NotificationRecipientPreview> result =
                    repository.previewNotificationRecipients(request);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    setCancelPreview(new CancelPreviewState(
                            ((ApiCallResult.Success<NotificationRecipientPreview>) result)
                                    .getValue(), null, false, forDate, entityId));
                } else {
                    setCancelPreview(new CancelPreviewState(null,
                            ((ApiCallResult.Failure<NotificationRecipientPreview>) result)
                                    .getError(), false, forDate, entityId));
                }
            });
        });
    }

    private void setCancelPreview(CancelPreviewState next) {
        lastCancelPreview = next;
        try {
            cancelPreview.postValue(next);
        } catch (Throwable ignored) {
            // No main looper available (plain JVM unit tests); lastCancelPreview is the copy.
        }
    }

    public void publish() {
        if (menu == null || !menu.isDraft()) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, false, null, null,
                notificationEnabled, notifyAt, true, null, null, false, null, false,
                null));
        background.execute(() -> {
            ApiCallResult<Menu> result = repository.publishMenu(menu.id,
                    new PublishMenuRequest(notificationEnabled, notifyAt));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    this.menu = ((ApiCallResult.Success<Menu>) result).getValue();
                    setState(new EditorUiState(this.menu, selectedDate(this.menu), false,
                            null, false, null, publishMessage(this.menu),
                            this.menu.notificationEnabled == null || this.menu.notificationEnabled,
                            this.menu.notifyAt, false, null, null, false, null, false,
                            null));
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), false, null, null,
                            notificationEnabled, notifyAt, false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), null,
                            false, null, false, null));
                }
            });
        });
    }

    /* ---------- Cancel ---------- */

    public void cancelMenu(String reason) {
        if (menu == null) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, true,
                null));
        background.execute(() -> {
            ApiCallResult<Menu> result = repository.cancelMenu(menu.id,
                    new CancelMenuRequest(reason));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    this.menu = ((ApiCallResult.Success<Menu>) result).getValue();
                    setState(new EditorUiState(this.menu, selectedDate(this.menu), false,
                            null, false, null, "Menu cancelled.", notificationEnabled, notifyAt,
                            false, null, null, false, null, false, null));
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false,
                            ((ApiCallResult.Failure<Menu>) result).getError(), false, null, null,
                            notificationEnabled, notifyAt, false, null, null,
                            false, null, true,
                            ((ApiCallResult.Failure<Menu>) result).getError()));
                }
            });
        });
    }

    public void cancelSelectedDate(String reason) {
        MenuDate date = selectedDate();
        if (date == null || menu == null) return;
        setState(new EditorUiState(menu, selectedDate(menu), false, null, false, null, null,
                notificationEnabled, notifyAt, false, null, null, false, null, true,
                null));
        background.execute(() -> {
            ApiCallResult<MenuDate> result = repository.cancelMenuDate(date.id,
                    new CancelMenuDateRequest(reason));
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    MenuDate cancelled = ((ApiCallResult.Success<MenuDate>) result).getValue();
                    List<MenuDate> nextDates = new ArrayList<>(menu.dates);
                    for (int i = 0; i < nextDates.size(); i++) {
                        if (nextDates.get(i).id.equals(date.id)) {
                            nextDates.set(i, cancelled);
                            break;
                        }
                    }
                    Menu nextMenu = new Menu(menu.id, menu.title, menu.notes, menu.status,
                            menu.notificationEnabled, menu.notifyAt, menu.notifySentAt,
                            menu.publishedAt, menu.cancelledAt, menu.cancellationReason, nextDates,
                            menu.version, menu.createdAt, menu.updatedAt);
                    this.menu = nextMenu;
                    setState(new EditorUiState(this.menu, selectedDate(this.menu), false,
                            null, false, null, "Baking day cancelled.", notificationEnabled,
                            notifyAt, false, null, null, false, null, false, null));
                } else {
                    setState(new EditorUiState(menu, selectedDate(menu), false,
                            ((ApiCallResult.Failure<MenuDate>) result).getError(), false, null,
                            null, notificationEnabled, notifyAt, false, null, null,
                            false, null, true,
                            ((ApiCallResult.Failure<MenuDate>) result).getError()));
                }
            });
        });
    }

    /* ---------- helpers ---------- */

    private static String publishMessage(Menu published) {
        if (published == null) return "Menu published.";
        if (Boolean.FALSE.equals(published.notificationEnabled)) {
            return "Menu published. Customers were not notified.";
        }
        if (published.notifySentAt != null) {
            return "Menu published \u2014 notification sent.";
        }
        if (published.notifyAt != null) {
            String at = MenuDateUtils.formatDenverDateTime(published.notifyAt);
            try {
                if (Instant.parse(published.notifyAt).isAfter(Instant.now())) {
                    return "Menu published \u2014 notification scheduled for " + at + ".";
                }
            } catch (RuntimeException ignored) {
                return "Menu published \u2014 notification scheduled for " + at + ".";
            }
            return "Menu published \u2014 notification is queued to send now.";
        }
        return "Menu published.";
    }

    /** Publish a state to LiveData (safe off the main thread) and keep a synchronous copy. */
    private void setState(EditorUiState next) {
        this.lastState = next;
        try {
            state.postValue(next);
        } catch (Throwable ignored) {
            // No main looper available (plain JVM unit tests); lastState is the synchronous copy.
        }
    }

    /** Synchronous snapshot of the latest state, used by plain-JVM unit tests. */
    public EditorUiState getLastState() {
        return lastState;
    }

    private EditorUiState buildState(boolean loading, ApiError error, String saveMessage) {
        return new EditorUiState(menu, selectedDate(menu), loading, error, false, null, saveMessage,
                notificationEnabled, notifyAt, false, null, null, false, null, false,
                null);
    }

    private static final class PickupWindowReconciliation {
        final List<PickupWindow> saved;
        final ApiError failure;

        PickupWindowReconciliation(List<PickupWindow> saved, ApiError failure) {
            this.saved = saved;
            this.failure = failure;
        }
    }

    private MenuDate selectedDate(Menu menu) {
        if (menu == null) return null;
        for (MenuDate date : menu.dates) {
            if (date.id.equals(selectedMenuDateId)) return date;
        }
        return null;
    }

}
