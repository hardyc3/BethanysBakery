package com.bethanysbakery.admin.feature.notifications;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.bethanysbakery.admin.feature.menus.RecipientChannelCounts;
import com.bethanysbakery.admin.feature.menus.RecipientPreviewItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Lazy paging for the shared read-only recipient preview panel. Every page is fetched from
 * previewNotificationRecipients; the client never derives recipients or mutations locally.
 */
@HiltViewModel
public final class RecipientPreviewViewModel extends ViewModel {

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return work -> new android.os.Handler(android.os.Looper.getMainLooper()).post(work);
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    public static final class PreviewState {
        public final String eventType;
        public final String asOf;
        public final int customerCount;
        public final RecipientChannelCounts channelCounts;
        public final List<RecipientPreviewItem> items;
        public final int page;
        public final int size;
        public final int total;
        public final boolean loading;
        public final ApiError error;

        PreviewState(String eventType, String asOf, int customerCount,
                     RecipientChannelCounts channelCounts, List<RecipientPreviewItem> items,
                     int page, int size, int total, boolean loading, ApiError error) {
            this.eventType = eventType;
            this.asOf = asOf;
            this.customerCount = customerCount;
            this.channelCounts = channelCounts;
            this.items = items == null ? Collections.emptyList() : items;
            this.page = page;
            this.size = size;
            this.total = total;
            this.loading = loading;
            this.error = error;
        }

        public boolean hasMore() {
            return items.size() < total;
        }
    }

    private static final int PAGE_SIZE = 20;
    private static final PreviewState EMPTY = new PreviewState(
            null, null, 0, null, Collections.emptyList(), -1, PAGE_SIZE, 0, false, null);

    private final NotificationRepository repository;
    private final Executor background;
    private final UiPoster ui;
    private final MutableLiveData<PreviewState> state = new MutableLiveData<>(EMPTY);

    private String eventType;
    private String entityType;
    private String entityId;
    private PreviewState lastState = EMPTY;

    @Inject
    public RecipientPreviewViewModel(NotificationRepository repository, Executor background) {
        this(repository, background, UiPoster.main());
    }

    public RecipientPreviewViewModel(NotificationRepository repository, Executor background,
                                     UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<PreviewState> getState() {
        return state;
    }

    public PreviewState getLastState() {
        return lastState;
    }

    /** Load page 0 for the supplied entity identity. Repeated calls restart at page 0. */
    public void load(String eventType, String entityType, String entityId) {
        this.eventType = eventType;
        this.entityType = entityType;
        this.entityId = entityId;
        loadPage(0, false);
    }

    public void loadMore() {
        PreviewState current = lastState;
        if (current == null || current.loading || !current.hasMore() || entityId == null) return;
        loadPage(current.page + 1, true);
    }

    private void loadPage(int page, boolean append) {
        if (eventType == null || entityType == null || entityId == null) return;
        PreviewState prior = append ? lastState : EMPTY;
        publish(new PreviewState(append ? prior.eventType : eventType,
                append ? prior.asOf : null,
                append ? prior.customerCount : 0,
                append ? prior.channelCounts : null,
                append ? prior.items : Collections.emptyList(),
                append ? prior.page : -1,
                append ? prior.size : PAGE_SIZE,
                append ? prior.total : 0,
                true, null));
        background.execute(() -> {
            ApiCallResult<NotificationRecipientPreview> result =
                    repository.preview(eventType, entityType, entityId, page, PAGE_SIZE);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    NotificationRecipientPreview preview =
                            ((ApiCallResult.Success<NotificationRecipientPreview>) result).getValue();
                    List<RecipientPreviewItem> items = new ArrayList<>();
                    if (append) items.addAll(lastState.items);
                    if (preview != null && preview.items != null) items.addAll(preview.items);
                    publish(new PreviewState(
                            preview == null ? eventType : preview.eventType,
                            preview == null ? lastState.asOf : preview.asOf,
                            preview == null ? lastState.customerCount
                                    : value(preview.customerCount),
                            preview == null ? lastState.channelCounts : preview.channelCounts,
                            items,
                            preview == null ? page : value(preview.page),
                            preview == null ? PAGE_SIZE : value(preview.size),
                            preview == null ? lastState.total : value(preview.total),
                            false, null));
                } else {
                    ApiError error =
                            ((ApiCallResult.Failure<NotificationRecipientPreview>) result).getError();
                    publish(new PreviewState(prior.eventType, prior.asOf, prior.customerCount,
                            prior.channelCounts, prior.items, prior.page, prior.size,
                            prior.total, false, error));
                }
            });
        });
    }

    private static int value(Integer value) {
        return value == null ? 0 : value;
    }

    private void publish(PreviewState next) {
        lastState = next;
        try {
            state.postValue(next);
        } catch (Throwable ignored) {
            // Plain JVM tests may not have a main looper; lastState remains synchronous.
        }
    }
}
