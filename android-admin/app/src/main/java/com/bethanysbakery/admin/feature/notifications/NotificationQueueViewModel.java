package com.bethanysbakery.admin.feature.notifications;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Notification queue filters, lazy paging, and failed-delivery retry. */
@HiltViewModel
public final class NotificationQueueViewModel extends ViewModel {

    public enum Filter {
        FAILED("FAILED", "Failed"),
        QUEUED("QUEUED", "Queued"),
        SENT("SENT", "Sent"),
        SUPPRESSED("SUPPRESSED", "Suppressed");

        public final String apiValue;
        public final String label;

        Filter(String apiValue, String label) {
            this.apiValue = apiValue;
            this.label = label;
        }
    }

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return work -> new android.os.Handler(android.os.Looper.getMainLooper()).post(work);
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    public static final class QueueState {
        public final List<NotificationModels.NotificationItem> items;
        public final long total;
        public final Filter filter;
        public final boolean loading;
        public final boolean retrying;
        public final ApiError error;
        public final String message;
        public final int page;

        QueueState(List<NotificationModels.NotificationItem> items, long total, Filter filter,
                   boolean loading, boolean retrying, ApiError error, String message, int page) {
            this.items = items == null ? Collections.emptyList() : items;
            this.total = total;
            this.filter = filter == null ? Filter.FAILED : filter;
            this.loading = loading;
            this.retrying = retrying;
            this.error = error;
            this.message = message;
            this.page = page;
        }

        public boolean hasMore() {
            return items.size() < total;
        }
    }

    private static final int PAGE_SIZE = 50;
    private static final QueueState EMPTY = new QueueState(Collections.emptyList(), 0,
            Filter.FAILED, false, false, null, null, -1);

    private final NotificationRepository repository;
    private final Executor background;
    private final UiPoster ui;
    private final MutableLiveData<QueueState> state = new MutableLiveData<>(EMPTY);
    private QueueState lastState = EMPTY;

    @Inject
    public NotificationQueueViewModel(NotificationRepository repository, Executor background) {
        this(repository, background, UiPoster.main());
    }

    public NotificationQueueViewModel(NotificationRepository repository, Executor background,
                                      UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<QueueState> getState() {
        return state;
    }

    public QueueState getLastState() {
        return lastState;
    }

    public void setFilter(Filter filter) {
        if (filter == null || filter == lastState.filter) {
            load();
            return;
        }
        publish(new QueueState(Collections.emptyList(), 0, filter, true, false, null, null, -1));
        loadPage(0, false, false);
    }

    public void load() {
        loadPage(0, false, false);
    }

    public void loadMore() {
        if (lastState.loading || !lastState.hasMore()) return;
        if (lastState.page < 0) {
            loadPage(0, false, false);
            return;
        }
        loadPage(lastState.page + 1, true, true);
    }

    public void retry(String notificationId) {
        if (notificationId == null || notificationId.isEmpty() || lastState.retrying) return;
        publish(new QueueState(lastState.items, lastState.total, lastState.filter,
                lastState.loading, true, null, null, lastState.page));
        background.execute(() -> {
            ApiCallResult<NotificationModels.NotificationItem> result =
                    repository.retry(notificationId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    publish(new QueueState(lastState.items, lastState.total, lastState.filter,
                            false, false, null, "Notification requeued. Queue refreshed.",
                            lastState.page));
                    loadPage(0, false, true);
                } else {
                    ApiError error =
                            ((ApiCallResult.Failure<NotificationModels.NotificationItem>) result)
                                    .getError();
                    String message = error != null && error.getStatus() != null
                            && error.getStatus() == 409
                            ? "Notification is no longer retryable. Queue refreshed."
                            : null;
                    publish(new QueueState(lastState.items, lastState.total, lastState.filter,
                            false, false, error, message, lastState.page));
                    if (error != null && error.getStatus() != null && error.getStatus() == 409) {
                        loadPage(0, false, true);
                    }
                }
            });
        });
    }

    private void loadPage(int page, boolean append, boolean preserveStatus) {
        Filter filter = lastState.filter;
        ApiError priorError = preserveStatus ? lastState.error : null;
        String priorMessage = preserveStatus ? lastState.message : null;
        QueueState prior = append ? lastState : new QueueState(
                Collections.emptyList(), 0, filter, true, false, priorError, priorMessage, -1);
        publish(new QueueState(append ? prior.items : Collections.emptyList(),
                append ? prior.total : 0, filter, true, prior.retrying, prior.error,
                prior.message, append ? prior.page : -1));
        background.execute(() -> {
            ApiCallResult<NotificationModels.NotificationList> result =
                    repository.list(filter.apiValue, page, PAGE_SIZE);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    NotificationModels.NotificationList list =
                            ((ApiCallResult.Success<NotificationModels.NotificationList>) result)
                                    .getValue();
                    List<NotificationModels.NotificationItem> items = new ArrayList<>();
                    if (append) items.addAll(lastState.items);
                    if (list != null && list.items != null) items.addAll(list.items);
                    publish(new QueueState(items, list == null ? 0 : list.total, filter,
                            false, false, preserveStatus ? lastState.error : null,
                            lastState.message, page));
                } else {
                    ApiError error =
                            ((ApiCallResult.Failure<NotificationModels.NotificationList>) result)
                                    .getError();
                    publish(new QueueState(lastState.items, lastState.total, filter,
                            false, false, error, lastState.message, lastState.page));
                }
            });
        });
    }

    private void publish(QueueState next) {
        lastState = next;
        try {
            state.postValue(next);
        } catch (Throwable ignored) {
            // Plain JVM tests may not have a main looper; lastState remains synchronous.
        }
    }
}
