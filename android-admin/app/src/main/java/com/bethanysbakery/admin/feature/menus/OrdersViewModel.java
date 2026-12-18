package com.bethanysbakery.admin.feature.menus;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public final class OrdersViewModel extends ViewModel {
    public enum Action {
        ACCEPT, REJECT, READY, COMPLETE, CANCEL, DELAY, MARK_PAID, MARK_UNPAID
    }

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return work -> new android.os.Handler(android.os.Looper.getMainLooper()).post(work);
        }
    }

    public static final class UiState {
        public final List<OrderModels.AdminOrder> orders;
        public final OrderModels.AdminSummary summary;
        public final OrderModels.BakeList bakeList;
        public final Menu menu;
        public final String date;
        public final OrderStateMapping.Filter filter;
        public final boolean loading;
        public final ApiError error;
        public final String message;

        UiState(List<OrderModels.AdminOrder> orders, OrderModels.AdminSummary summary,
                OrderModels.BakeList bakeList, Menu menu, String date,
                OrderStateMapping.Filter filter, boolean loading, ApiError error, String message) {
            this.orders = orders == null ? Collections.emptyList() : orders;
            this.summary = summary;
            this.bakeList = bakeList;
            this.menu = menu;
            this.date = date;
            this.filter = filter;
            this.loading = loading;
            this.error = error;
            this.message = message;
        }

        public List<OrderModels.AdminOrder> visibleOrders() {
            List<OrderModels.AdminOrder> visible = new ArrayList<>();
            for (OrderModels.AdminOrder order : orders) {
                if (OrderStateMapping.matchesFilter(order.status, filter)) visible.add(order);
            }
            return visible;
        }

        public long prepCount() {
            if (summary != null) return summary.pending + summary.accepted;
            return count(OrderStateMapping.Filter.TO_PREP);
        }

        public long readyCount() {
            return summary == null ? count(OrderStateMapping.Filter.READY) : summary.ready;
        }

        private long count(OrderStateMapping.Filter requested) {
            long count = 0;
            for (OrderModels.AdminOrder order : orders) {
                if (OrderStateMapping.matchesFilter(order.status, requested)) count++;
            }
            return count;
        }
    }

    public static final class PreviewState {
        public final NotificationRecipientPreview preview;
        public final ApiError error;
        public final boolean loading;

        PreviewState(NotificationRecipientPreview preview, ApiError error, boolean loading) {
            this.preview = preview;
            this.error = error;
            this.loading = loading;
        }
    }

    public static final class DetailState {
            public final OrderModels.AdminOrder order;
            public final ApiError error;
            public final boolean loading;
            public final String message;

            DetailState(OrderModels.AdminOrder order, ApiError error, boolean loading, String message) {
                this.order = order;
                this.error = error;
                this.loading = loading;
                this.message = message;
            }
    }

    public static final class BakeListState {
            public final OrderModels.BakeList bakeList;
            public final MenuDate menuDate;
            public final ApiError error;
            public final boolean loading;
            public final String date;

            BakeListState(OrderModels.BakeList bakeList, MenuDate menuDate, ApiError error,
                          boolean loading, String date) {
                this.bakeList = bakeList;
                this.menuDate = menuDate;
                this.error = error;
                this.loading = loading;
                this.date = date;
        }
    }

    public static final class ReminderState {
        public final ApiError error;
        public final String message;
        public final boolean sending;

        ReminderState(ApiError error, String message, boolean sending) {
            this.error = error;
            this.message = message;
            this.sending = sending;
        }
    }

    private static final ZoneId BAKERY_ZONE = ZoneId.of("America/Denver");
    private final AdminOrderRepository repository;
    private final Executor background;
    private final UiPoster ui;
    private String date = LocalDate.now(BAKERY_ZONE).toString();
    private OrderStateMapping.Filter filter = OrderStateMapping.Filter.ALL;
    private String message;
    private String detailMessage;
    private static final UiState EMPTY = new UiState(Collections.emptyList(), null, null, null,
            LocalDate.now(BAKERY_ZONE).toString(), OrderStateMapping.Filter.ALL, false, null, null);
    private final MutableLiveData<UiState> state = new MutableLiveData<>(EMPTY);
    private final MutableLiveData<PreviewState> previewState =
            new MutableLiveData<>(new PreviewState(null, null, false));
    private final MutableLiveData<DetailState> detailState =
            new MutableLiveData<>(new DetailState(null, null, false, null));
    private final MutableLiveData<BakeListState> bakeListState =
            new MutableLiveData<>(new BakeListState(null, null, null, false, date));
    private final MutableLiveData<ReminderState> reminderState =
            new MutableLiveData<>(new ReminderState(null, null, false));
    private UiState lastState = EMPTY;

    @Inject
    public OrdersViewModel(AdminOrderRepository repository, Executor background) {
        this(repository, background, UiPoster.main());
    }

    OrdersViewModel(AdminOrderRepository repository, Executor background, UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<UiState> getState() {
        return state;
    }

    @NonNull
    public LiveData<PreviewState> getPreviewState() {
        return previewState;
    }

    @NonNull
    public LiveData<DetailState> getDetailState() {
        return detailState;
    }

    @NonNull
    public LiveData<BakeListState> getBakeListState() {
        return bakeListState;
    }

    @NonNull
    public LiveData<ReminderState> getReminderState() {
        return reminderState;
    }

    public UiState getLastState() {
        return lastState;
    }

    public void setFilter(OrderStateMapping.Filter filter) {
        this.filter = filter;
        publish(copy(lastState, date, filter, lastState.loading, lastState.error, message));
    }

    public void setDate(String date) {
        if (date == null || date.isEmpty()) return;
        if (!date.equals(this.date)) {
            publish(new UiState(Collections.emptyList(), null, null, null, date, filter,
                    false, null, null));
        }
        this.date = date;
        load(true);
    }

    public void load() {
        load(true);
    }

    private void load(boolean clearMessage) {
        if (clearMessage) message = null;
        publish(copy(lastState, date, filter, true, null, message));
        String selectedDate = date;
        background.execute(() -> {
            ApiCallResult<List<OrderModels.AdminOrder>> ordersResult =
                    repository.listAll(selectedDate);
            ApiCallResult<OrderModels.AdminSummary> summaryResult =
                    repository.summary(selectedDate);
            ApiCallResult<OrderModels.BakeList> bakeResult = repository.bakeList(selectedDate);
            ApiCallResult<Menu> menuResult = menuForDate(selectedDate);
            ui.post(() -> {
                List<OrderModels.AdminOrder> orders = lastState.orders;
                OrderModels.AdminSummary summary = lastState.summary;
                OrderModels.BakeList bakeList = lastState.bakeList;
                Menu menu = lastState.menu;
                ApiError error = null;
                if (ordersResult instanceof ApiCallResult.Success) {
                    orders = ((ApiCallResult.Success<List<OrderModels.AdminOrder>>) ordersResult)
                            .getValue();
                } else {
                    error = ((ApiCallResult.Failure<List<OrderModels.AdminOrder>>) ordersResult)
                            .getError();
                }
                if (summaryResult instanceof ApiCallResult.Success) {
                    summary = ((ApiCallResult.Success<OrderModels.AdminSummary>) summaryResult)
                            .getValue();
                } else if (error == null) {
                    error = ((ApiCallResult.Failure<OrderModels.AdminSummary>) summaryResult)
                            .getError();
                }
                if (bakeResult instanceof ApiCallResult.Success) {
                    bakeList = ((ApiCallResult.Success<OrderModels.BakeList>) bakeResult).getValue();
                } else if (error == null) {
                    error = ((ApiCallResult.Failure<OrderModels.BakeList>) bakeResult).getError();
                }
                if (menuResult instanceof ApiCallResult.Success) {
                    menu = ((ApiCallResult.Success<Menu>) menuResult).getValue();
                } else if (error == null) {
                    error = ((ApiCallResult.Failure<Menu>) menuResult).getError();
                }
                publish(new UiState(orders, summary, bakeList, menu, selectedDate, filter,
                        false, error, message));
            });
        });
    }

    private ApiCallResult<Menu> menuForDate(String selectedDate) {
        ApiCallResult<List<MenuSummary>> menus = repository.listPublishedMenus();
        if (menus instanceof ApiCallResult.Failure) {
            return new ApiCallResult.Failure<>(
                    ((ApiCallResult.Failure<List<MenuSummary>>) menus).getError());
        }
        for (MenuSummary summary :
                ((ApiCallResult.Success<List<MenuSummary>>) menus).getValue()) {
            if (summary.dates != null && summary.dates.contains(selectedDate)) {
                return repository.getMenu(summary.id);
            }
        }
        return new ApiCallResult.Success<>(null);
    }

    public void preview(String eventType, String orderId) {
        preview(eventType, "ORDER", orderId);
    }

    public void preview(String eventType, String entityType, String entityId) {
        previewState.postValue(new PreviewState(null, null, true));
        background.execute(() -> {
            ApiCallResult<NotificationRecipientPreview> result =
                    repository.preview(eventType, entityType, entityId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    previewState.setValue(new PreviewState(
                            ((ApiCallResult.Success<NotificationRecipientPreview>) result)
                                    .getValue(), null, false));
                } else {
                    previewState.setValue(new PreviewState(null,
                            ((ApiCallResult.Failure<NotificationRecipientPreview>) result)
                                    .getError(), false));
                }
            });
        });
    }

    public void loadOrder(String orderId) {
        detailState.postValue(new DetailState(detailState.getValue() == null
                ? null : detailState.getValue().order, null, true, detailMessage));
        background.execute(() -> {
            ApiCallResult<OrderModels.AdminOrder> result = repository.get(orderId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    detailState.setValue(new DetailState(
                            ((ApiCallResult.Success<OrderModels.AdminOrder>) result).getValue(),
                            null, false, detailMessage));
                } else {
                    detailState.setValue(new DetailState(null,
                            ((ApiCallResult.Failure<OrderModels.AdminOrder>) result).getError(),
                            false, detailMessage));
                }
            });
        });
    }

    public void loadBakeList(String date) {
        BakeListState previous = bakeListState.getValue();
        boolean dateChanged = previous == null || !date.equals(previous.date);
        if (dateChanged) {
            reminderState.postValue(new ReminderState(null, null, false));
        }
        OrderModels.BakeList prior = dateChanged ? null : previous.bakeList;
        MenuDate priorDate = dateChanged ? null : previous.menuDate;
        bakeListState.postValue(new BakeListState(prior, priorDate, null, true, date));
        background.execute(() -> {
            ApiCallResult<OrderModels.BakeList> result = repository.bakeList(date);
            ApiCallResult<Menu> menuResult = menuForDate(date);
            ui.post(() -> {
                OrderModels.BakeList bakeList = null;
                MenuDate menuDate = null;
                ApiError error = null;
                if (result instanceof ApiCallResult.Success) {
                    bakeList = ((ApiCallResult.Success<OrderModels.BakeList>) result).getValue();
                } else {
                    error = ((ApiCallResult.Failure<OrderModels.BakeList>) result).getError();
                }
                if (menuResult instanceof ApiCallResult.Success) {
                    Menu menu = ((ApiCallResult.Success<Menu>) menuResult).getValue();
                    menuDate = findMenuDate(menu, date);
                } else if (error == null) {
                    error = ((ApiCallResult.Failure<Menu>) menuResult).getError();
                }
                bakeListState.setValue(new BakeListState(bakeList, menuDate, error, false, date));
            });
        });
    }

    private static MenuDate findMenuDate(Menu menu, String bakeDate) {
        if (menu == null || menu.dates == null) return null;
        for (MenuDate menuDate : menu.dates) {
            if (bakeDate.equals(menuDate.bakeDate)) return menuDate;
        }
        return null;
    }

    public void sendReminder(String menuDateId) {
        if (menuDateId == null || menuDateId.isEmpty()) return;
        ReminderState current = reminderState.getValue();
        if (current != null && current.sending) return;
        reminderState.postValue(new ReminderState(null, null, true));
        background.execute(() -> {
            ApiCallResult<Void> result = repository.sendReminder(menuDateId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    reminderState.setValue(new ReminderState(null, "Reminder queued.", false));
                    BakeListState bakeState = bakeListState.getValue();
                    if (bakeState != null) loadBakeList(bakeState.date);
                } else {
                    ApiError error = ((ApiCallResult.Failure<Void>) result).getError();
                    reminderState.setValue(new ReminderState(error, null, false));
                }
            });
        });
    }

    public void execute(Action action, OrderModels.AdminOrder order, String reason) {
        if (order == null || order.id == null || !isAllowed(action, order.status)) return;
        background.execute(() -> {
            ApiCallResult<?> result;
            switch (action) {
                case ACCEPT:
                    result = repository.accept(order.id);
                    break;
                case REJECT:
                    result = repository.reject(order.id, reason);
                    break;
                case READY:
                    result = repository.markReady(order.id);
                    break;
                case COMPLETE:
                    result = repository.complete(order.id);
                    break;
                case CANCEL:
                    result = repository.cancel(order.id, reason);
                    break;
                case DELAY:
                    result = repository.delay(order.id, reason);
                    break;
                case MARK_PAID:
                    result = repository.updatePayment(order.id, true,
                            reason == null ? "VENMO" : reason);
                    break;
                case MARK_UNPAID:
                    result = repository.updatePayment(order.id, false, null);
                    break;
                default:
                    return;
            }
            ui.post(() -> {
                if (result instanceof ApiCallResult.Failure) {
                    ApiError error = ((ApiCallResult.Failure<?>) result).getError();
                    message = isConflict(error)
                            ? "Order changed on server. Refreshed current order state."
                            : error.getDetail() == null ? error.getTitle() : error.getDetail();
                    detailMessage = message;
                    publish(copy(lastState, date, filter, false, error, message));
                    load(false);
                } else {
                    message = "Order updated.";
                    detailMessage = message;
                    load(false);
                }
                loadOrder(order.id);
            });
        });
    }

    private static boolean isAllowed(Action action, String status) {
        switch (action) {
            case ACCEPT: return OrderStateMapping.canAccept(status);
            case REJECT: return OrderStateMapping.canReject(status);
            case READY: return OrderStateMapping.canMarkReady(status);
            case COMPLETE: return OrderStateMapping.canMarkCompleted(status);
            case CANCEL: return OrderStateMapping.canCancel(status);
            case DELAY: return OrderStateMapping.canNotifyDelay(status);
            case MARK_PAID:
            case MARK_UNPAID:
                return status != null && !("REJECTED".equals(status)
                        || "CANCELLED".equals(status) || "EXPIRED".equals(status));
            default:
                return false;
        }
    }

    private static boolean isConflict(ApiError error) {
        return error != null && error.getStatus() != null && error.getStatus() == 409;
    }

    private void publish(UiState next) {
        lastState = next;
        state.postValue(next);
    }

    private static UiState copy(UiState prior, String date, OrderStateMapping.Filter filter,
                                boolean loading, ApiError error, String message) {
        return new UiState(prior.orders, prior.summary, prior.bakeList, prior.menu, date, filter,
                loading, error, message);
    }
}
