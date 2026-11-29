package com.bethanysbakery.admin.feature.login;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.storage.PairedDevice;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;
import com.bethanysbakery.admin.feature.pairing.PairingViewModel.UiPoster;
import com.bethanysbakery.admin.feature.pairing.UnpairUseCase;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public final class PostPairingViewModel extends ViewModel {

    private final PairedDeviceStore store;
    private final UnpairUseCase unpair;
    private final Executor background;
    private final UiPoster ui;

    private final MutableLiveData<PostPairingUiState> state =
            new MutableLiveData<>(new PostPairingUiState("", 0L));
    private final MutableLiveData<Boolean> unpaired = new MutableLiveData<>(false);

    @Inject
    public PostPairingViewModel(PairedDeviceStore store, UnpairUseCase unpair) {
        this(store, unpair, Executors.newSingleThreadExecutor(), UiPoster.main());
    }

    public PostPairingViewModel(PairedDeviceStore store, UnpairUseCase unpair,
                                Executor background, UiPoster ui) {
        this.store = store;
        this.unpair = unpair;
        this.background = background;
        this.ui = ui;
    }

    @NonNull
    public LiveData<PostPairingUiState> getState() {
        return state;
    }

    @NonNull
    public LiveData<Boolean> getUnpaired() {
        return unpaired;
    }

    public void initialise(String deviceId, long certificateExpiresAt) {
        ui.post(() -> state.setValue(new PostPairingUiState(deviceId, certificateExpiresAt)));
        background.execute(() -> {
            PairedDevice paired = store.load();
            if (paired == null || !paired.getDeviceId().equals(deviceId)) return;
            long expiry = paired.getCertificateExpiresAt().getEpochSecond();
            ui.post(() -> state.setValue(new PostPairingUiState(deviceId, expiry)));
        });
    }

    public void unpairDevice() {
        background.execute(() -> {
            safeUnpair();
            ui.post(() -> unpaired.setValue(true));
        });
    }

    private void safeUnpair() {
        try {
            unpair.invoke();
        } catch (IllegalStateException ignored) {
            // UnpairUseCase clears keys and API key even when a secret file delete fails.
        }
    }
}
