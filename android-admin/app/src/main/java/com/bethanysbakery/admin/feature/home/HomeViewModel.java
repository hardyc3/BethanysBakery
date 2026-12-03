package com.bethanysbakery.admin.feature.home;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.session.AuthRepository;

import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public final class HomeViewModel extends ViewModel {

    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            return r -> new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    private final AuthRepository session;
    private final Executor background;
    private final UiPoster ui;

    private final MutableLiveData<HomeUiState> state = new MutableLiveData<>(new HomeUiState("", false));

    @Inject
    public HomeViewModel(AuthRepository session) {
        this(session, java.util.concurrent.Executors.newSingleThreadExecutor(), UiPoster.main());
    }

    public HomeViewModel(AuthRepository session, Executor background, UiPoster ui) {
        this.session = session;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<HomeUiState> getState() {
        return state;
    }

    public void setProfile(AdminProfile profile) {
        state.setValue(new HomeUiState(profile.name == null ? profile.email : profile.name, false));
    }

    public void onLogoutClicked() {
        background.execute(() -> {
            session.logout();
            ui.post(() -> state.setValue(new HomeUiState(state.getValue().getAdminName(), true)));
        });
    }

    public boolean isLoggingOut() {
        return state.getValue() != null && state.getValue().isLoggingOut();
    }

    public static final class HomeUiState {
        private final String adminName;
        private final boolean loggingOut;

        public HomeUiState(String adminName, boolean loggingOut) {
            this.adminName = adminName == null ? "" : adminName;
            this.loggingOut = loggingOut;
        }

        public String getAdminName() { return adminName; }
        public boolean isLoggingOut() { return loggingOut; }
    }
}
