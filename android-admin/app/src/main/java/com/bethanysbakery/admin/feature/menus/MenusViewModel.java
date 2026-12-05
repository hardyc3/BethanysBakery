package com.bethanysbakery.admin.feature.menus;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;

import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** View model for the Menus tab: draft/published/cancelled menu list. */
@HiltViewModel
public final class MenusViewModel extends ViewModel {

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return r -> new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    public static final class UiState {
        public final List<MenuSummary> menus;
        public final boolean loading;
        public final ApiError error;
        public final MenuStatus filter;

        public UiState(List<MenuSummary> menus, boolean loading, ApiError error,
                       MenuStatus filter) {
            this.menus = menus == null ? java.util.Collections.emptyList() : menus;
            this.loading = loading;
            this.error = error;
            this.filter = filter;
        }
    }

    private final MenuRepository repository;
    private final Executor background;
    private final UiPoster ui;
    private static final UiState INITIAL_STATE = new UiState(java.util.Collections.emptyList(),
            false, null, MenuStatus.DRAFT);
    private final MutableLiveData<UiState> state = new MutableLiveData<>(INITIAL_STATE);
    private UiState lastState = INITIAL_STATE;

    @Inject
    public MenusViewModel(MenuRepository repository) {
        this(repository, java.util.concurrent.Executors.newSingleThreadExecutor(),
                UiPoster.main());
    }

    public MenusViewModel(MenuRepository repository, Executor background, UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<UiState> getState() {
        return state;
    }

    /** Publish a state to LiveData (safe off the main thread) and keep a synchronous copy. */
    private void setState(UiState next) {
        this.lastState = next;
        try {
            state.postValue(next);
        } catch (Throwable ignored) {
            // No main looper available (plain JVM unit tests); lastState is the synchronous copy.
        }
    }

    /** Synchronous snapshot of the latest state, used by plain-JVM unit tests. */
    public UiState getLastState() {
        return lastState;
    }

    public void setFilter(MenuStatus filter) {
        setState(new UiState(state.getValue().menus, false, null, filter));
        loadMenus();
    }

    public void loadMenus() {
        MenuStatus filter = state.getValue().filter;
        setState(new UiState(state.getValue().menus, true, null, filter));
        background.execute(() -> {
            ApiCallResult<List<MenuSummary>> result = repository.listMenus(filter);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    setState(new UiState(((ApiCallResult.Success<List<MenuSummary>>) result)
                                    .getValue(), false, null, filter));
                } else {
                    setState(new UiState(state.getValue().menus, false,
                            ((ApiCallResult.Failure<List<MenuSummary>>) result).getError(), filter));
                }
            });
        });
    }

    public void onCreateMenuClicked() {
        // Navigated to by the activity; kept here for symmetry and future title input.
    }
}
