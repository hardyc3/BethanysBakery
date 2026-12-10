package com.bethanysbakery.admin.feature.devices;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.feature.pairing.UnpairUseCase;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public final class DevicesViewModel extends ViewModel {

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
    private final UnpairUseCase unpair;
    private final Executor background;
    private final UiPoster ui;

    private final MutableLiveData<DevicesUiState> state =
            new MutableLiveData<>(new DevicesUiState(Collections.emptyList(), null, false, false, null));
    private final MutableLiveData<Boolean> unpaired = new MutableLiveData<>(false);

    @Inject
    public DevicesViewModel(AuthRepository session, UnpairUseCase unpair) {
        this(session, unpair, java.util.concurrent.Executors.newSingleThreadExecutor(), UiPoster.main());
    }

    public DevicesViewModel(AuthRepository session, UnpairUseCase unpair,
                            Executor background, UiPoster ui) {
        this.session = session;
        this.unpair = unpair;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<DevicesUiState> getState() {
        return state;
    }

    @NonNull
    public LiveData<Boolean> getUnpaired() {
        return unpaired;
    }

    public void loadDevices() {
        background.execute(() -> {
            ApiCallResult<List<AdminDeviceSummary>> result = session.devices();
            final List<AdminDeviceSummary> devices;
            final String error;
            if (result instanceof ApiCallResult.Success) {
                List<AdminDeviceSummary> value = ((ApiCallResult.Success<List<AdminDeviceSummary>>) result).getValue();
                devices = value == null ? Collections.emptyList() : value;
                error = null;
            } else {
                devices = Collections.emptyList();
                ApiError errorApi = ((ApiCallResult.Failure<?>) result).getError();
                error = errorApi == null ? null : errorApi.getTitle();
            }
            ui.post(() -> state.setValue(new DevicesUiState(devices, null, false, false, error)));
        });
    }

    public void onRevokeClicked(String deviceId, boolean isCurrent) {
        state.setValue(new DevicesUiState(state.getValue().getDevices(), deviceId,
                isCurrent, true, null));
    }

    public void onRevokeConfirmed() {
        DevicesUiState current = state.getValue();
        if (current == null || current.getPendingRevokeDeviceId() == null) return;
        String deviceId = current.getPendingRevokeDeviceId();
        boolean isCurrent = current.isPendingRevokeIsCurrent();
        background.execute(() -> {
            ApiCallResult<Void> result = session.revoke(deviceId);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    if (isCurrent) {
                        try {
                            unpair.invoke();
                        } catch (Exception ignored) {
                        }
                        session.signOut();
                        unpaired.setValue(true);
                    } else {
                        loadDevices();
                    }
                } else {
                    ApiError errorApi = ((ApiCallResult.Failure<?>) result).getError();
                    state.setValue(new DevicesUiState(current.getDevices(), null, false, false,
                            errorApi == null ? "Revoke failed." : errorApi.getTitle()));
                }
            });
        });
    }

    public void onRevokeCancelled() {
        DevicesUiState current = state.getValue();
        if (current == null) return;
        state.setValue(new DevicesUiState(current.getDevices(), null, false, false, current.getError()));
    }

    public static final class DevicesUiState {
        private final List<AdminDeviceSummary> devices;
        private final String pendingRevokeDeviceId;
        private final boolean pendingRevokeIsCurrent;
        private final boolean loading;
        private final String error;

        public DevicesUiState(List<AdminDeviceSummary> devices, String pendingRevokeDeviceId,
                              boolean pendingRevokeIsCurrent, boolean loading, String error) {
            this.devices = devices == null ? Collections.emptyList() : devices;
            this.pendingRevokeDeviceId = pendingRevokeDeviceId;
            this.pendingRevokeIsCurrent = pendingRevokeIsCurrent;
            this.loading = loading;
            this.error = error;
        }

        public List<AdminDeviceSummary> getDevices() { return devices; }
        public String getPendingRevokeDeviceId() { return pendingRevokeDeviceId; }
        public boolean isPendingRevokeIsCurrent() { return pendingRevokeIsCurrent; }
        public boolean isLoading() { return loading; }
        public String getError() { return error; }
    }
}
