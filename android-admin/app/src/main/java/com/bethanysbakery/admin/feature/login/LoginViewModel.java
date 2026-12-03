package com.bethanysbakery.admin.feature.login;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.AdminLoginRequest;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.error.ApiErrorPresenter;
import com.bethanysbakery.admin.core.session.AuthRepository;

import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Login screen state and actions. Never logs or stores password/TOTP/recovery code. */
@HiltViewModel
public final class LoginViewModel extends ViewModel {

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

    private final MutableLiveData<LoginUiState> state =
            new MutableLiveData<>(new LoginUiState("", "", "", "", false, false, null, false));
    private final MutableLiveData<Boolean> loginSuccess = new MutableLiveData<>(false);

    @Inject
    public LoginViewModel(AuthRepository session) {
        this(session, java.util.concurrent.Executors.newSingleThreadExecutor(), UiPoster.main());
    }

    public LoginViewModel(AuthRepository session, Executor background, UiPoster ui) {
        this.session = session;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<LoginUiState> getState() {
        return state;
    }

    @NonNull
    public LiveData<Boolean> getLoginSuccess() {
        return loginSuccess;
    }

    public void onEmailChanged(String email) {
        update(current -> current.with(email, current.getPassword(), current.getTotpCode(), current.getRecoveryCode()));
    }

    public void onPasswordChanged(String password) {
        update(current -> current.with(current.getEmail(), password, current.getTotpCode(), current.getRecoveryCode()));
    }

    public void onTotpChanged(String code) {
        update(current -> current.with(current.getEmail(), current.getPassword(), code, current.getRecoveryCode()));
    }

    public void onRecoveryChanged(String code) {
        update(current -> current.with(current.getEmail(), current.getPassword(), current.getTotpCode(), code));
    }

    public void onPasswordVisibilityToggled() {
        update(current -> current.withPasswordVisible(!current.isPasswordVisible()));
    }

    public void onLoginClicked() {
        LoginUiState current = state.getValue();
        if (current == null || current.isLoggingIn() || !current.isSubmitEnabled()) return;
        String email = current.getEmail();
        String password = current.getPassword();
        String totp = current.getTotpCode();
        String recovery = current.getRecoveryCode();
        // TOTP and recovery are alternatives: use whichever is present.
        String totpCode = totp.isEmpty() ? null : totp;
        String recoveryCode = recovery.isEmpty() ? null : recovery;
        background.execute(() -> login(email, password, totpCode, recoveryCode));
    }

    private void login(String email, String password, String totpCode, String recoveryCode) {
        update(current -> current.withLogin(true, null));
        try {
            AdminLoginRequest request = new AdminLoginRequest(email, password, totpCode,
                    recoveryCode, null);
            ApiCallResult<com.bethanysbakery.admin.core.network.AdminSession> result = session.login(request);
            if (result instanceof ApiCallResult.Success) {
                ui.post(() -> {
                    loginSuccess.setValue(true);
                    state.setValue(new LoginUiState(
                            email, "", "", "", false, false, null, false));
                });
            } else {
                String message = ApiErrorPresenter.message(((ApiCallResult.Failure<?>) result).getError());
                update(current -> current.withLogin(false, message));
            }
        } catch (Exception e) {
            update(current -> current.withLogin(false, "Login failed. Retry."));
        }
    }

    private void update(java.util.function.Function<LoginUiState, LoginUiState> change) {
        ui.post(() -> {
            LoginUiState current = state.getValue();
            if (current != null) state.setValue(change.apply(current));
        });
    }
}
