package com.bethanysbakery.admin.feature.pairing;

import android.os.Build;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.error.ApiErrorPresenter;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.DeviceApiKeyProvider;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;
import com.bethanysbakery.admin.core.security.CertificateExpiryChecker;
import com.bethanysbakery.admin.core.security.CertificateStatus;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.security.KeyMaterial;
import com.bethanysbakery.admin.core.storage.PairedDevice;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Function;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public final class PairingViewModel extends ViewModel {

    /** Posts UI work. Main thread in the app; direct in deterministic tests. */
    public interface UiPoster {
        void post(Runnable work);

        static UiPoster main() {
            android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
            return handler::post;
        }

        static UiPoster direct() {
            return Runnable::run;
        }
    }

    private final AdminBuildConfig config;
    private final PairingRepository repository;
    private final DeviceKeyManager keys;
    private final PairedDeviceStore store;
    private final DeviceApiKeyProvider apiKey;
    private final UnpairUseCase unpair;
    private final Executor background;
    private final UiPoster ui;

    private final MutableLiveData<PairingUiState> state =
            new MutableLiveData<>(new PairingUiState("", ""));
    private final MutableLiveData<PairingEffect> effect = new MutableLiveData<>();

    @Inject
    public PairingViewModel(AdminBuildConfig config, PairingRepository repository,
                            DeviceKeyManager keys, PairedDeviceStore store,
                            DeviceApiKeyProvider apiKey, UnpairUseCase unpair) {
        this(config, repository, keys, store, apiKey, unpair,
                Executors.newSingleThreadExecutor(), UiPoster.main());
    }

    /** Test seam: direct executor/poster makes pairing synchronous and observable. */
    public PairingViewModel(AdminBuildConfig config, PairingRepository repository,
                            DeviceKeyManager keys, PairedDeviceStore store,
                            DeviceApiKeyProvider apiKey, UnpairUseCase unpair,
                            Executor background, UiPoster ui) {
        this.config = config;
        this.repository = repository;
        this.keys = keys;
        this.store = store;
        this.apiKey = apiKey;
        this.unpair = unpair;
        this.background = background;
        this.ui = ui;
        updateState(current -> new PairingUiState(config.getPairUrl(), config.getAdminApiUrl()));
        background.execute(this::restoreOrExpire);
    }

    @NonNull
    public LiveData<PairingUiState> getState() {
        return state;
    }

    @NonNull
    public LiveData<PairingEffect> getEffect() {
        return effect;
    }

    public PairingUiState getStateValue() {
        return state.getValue();
    }

    public PairingEffect getEffectValue() {
        return effect.getValue();
    }

    public void onScanClicked() {
        updateState(current -> current.with(null, null, null, true, null, null, null, true));
    }

    public void onScanCancelled() {
        updateState(current -> current.with(null, null, null, false, null, null, null, false));
    }

    public void onManualToggled() {
        updateState(current -> current.with(null, null, null, null, null,
                !current.isShowManual(), null, true));
    }

    public void onFieldChanged(String pairUrl, String apiUrl, String code) {
        updateState(current -> current.with(pairUrl, apiUrl, code, null, null, null, null, true));
    }

    public void onQrScanned(String payload) {
        updateState(current -> current.with(null, null, null, false, null, null, null, false));
        if (isPairing()) return;
        background.execute(() -> handleParsed(PairingInputParser.parseQr(payload, config)));
    }

    public void onManualSubmit() {
        if (isPairing()) return;
        PairingUiState current = state.getValue();
        background.execute(() -> handleParsed(PairingInputParser.parseManual(
                current.getPairUrl(), current.getApiUrl(), current.getCode(), config)));
    }

    public void onMessageShown() {
        updateState(current -> current.with(null, null, null, null, null, null, null, true));
    }

    private boolean isPairing() {
        PairingUiState current = state.getValue();
        return current != null && current.isPairing();
    }

    private void restoreOrExpire() {
        PairedDevice paired = store.load();
        if (paired == null) return;
        CertificateStatus status = CertificateExpiryChecker.status(paired.getCertificateExpiresAt());
        if (status == CertificateStatus.EXPIRED) {
            safeUnpair();
            updateState(current -> current.with(null, null, null, null, null, null,
                    "Device certificate expired. Re-pair required.", false));
            return;
        }
        apiKey.set(paired.getApiKey());
        emitEffect(new PairingEffect.Paired(
                paired.getDeviceId(), paired.getCertificateExpiresAt().getEpochSecond()));
    }

    private void handleParsed(PairingInputResult parsed) {
        if (parsed instanceof PairingInputResult.Invalid) {
            PairingInputError error = ((PairingInputResult.Invalid) parsed).getError();
            updateState(current -> current.with(null, null, "", null, null, null,
                    inputMessage(error), false));
            return;
        }
        pair(((PairingInputResult.Valid) parsed).getInput());
    }

    private void pair(PairingInput input) {
        updateState(current -> current.with(null, null, null, null, true, null, null, true));
        String deviceName = Build.MODEL == null ? "Admin Device" : Build.MODEL;
        if (deviceName.length() > 80) deviceName = deviceName.substring(0, 80);
        KeyMaterial keyMaterial = keys.getOrCreateKeyMaterial(deviceName);
        ApiCallResult<PairDeviceResponse> result = repository.pair(input, keyMaterial, deviceName);

        if (result instanceof ApiCallResult.Failure) {
            // Failed pairing must not leave server-issued credentials or a usable local identity behind.
            safeUnpair();
            String message = ApiErrorPresenter.message(((ApiCallResult.Failure<PairDeviceResponse>) result).getError());
            updateState(current -> current.with(null, null, "", false, false, null, message, false));
            return;
        }

        PairDeviceResponse response = ((ApiCallResult.Success<PairDeviceResponse>) result).getValue();
        if (response == null || !response.isComplete()) {
            // Never persist a partial identity; any success missing credentials is a failed pairing.
            safeUnpair();
            updateState(current -> current.with(null, null, "", null, false, null,
                    "The server returned an incomplete pairing result. Retry.", false));
            return;
        }
        Instant expiry;
        try {
            expiry = Instant.parse(response.certificateExpiresAt);
        } catch (DateTimeParseException | NullPointerException e) {
            safeUnpair();
            updateState(current -> current.with(null, null, "", null, false, null,
                    "The server returned an invalid certificate expiry. Retry.", false));
            return;
        }
        keys.storeCertificateChain(response.clientCertificatePem, response.caCertificatePem);
        store.save(new PairedDevice(
                response.deviceId,
                input.getApiUrl().toString(),
                response.apiKey,
                expiry,
                Instant.now()));
        apiKey.set(response.apiKey);
        updateState(current -> current.with(null, null, "", null, false, null, null, true));
        emitEffect(new PairingEffect.Paired(response.deviceId, expiry.getEpochSecond()));
    }

    private void safeUnpair() {
        try {
            unpair.invoke();
        } catch (IllegalStateException ignored) {
            // UnpairUseCase still clears keys and the API key; a file-delete failure must not block UI recovery.
        }
    }

    private void updateState(Function<PairingUiState, PairingUiState> change) {
        ui.post(() -> {
            PairingUiState current = state.getValue();
            if (current != null) state.setValue(change.apply(current));
        });
    }

    private void emitEffect(PairingEffect value) {
        ui.post(() -> effect.setValue(value));
    }

    private static String inputMessage(PairingInputError error) {
        switch (error) {
            case MALFORMED_INPUT:
                return "Malformed pairing input. Check the QR or use manual entry.";
            case UNSUPPORTED_VERSION:
                return "This QR version is not supported.";
            case INVALID_PAIR_URL:
                return "Pairing endpoint is not allowed on this build.";
            case INVALID_API_URL:
                return "Admin API endpoint is not allowed on this build.";
            case BLANK_CODE:
                return "Pairing code is required.";
            default:
                return "Malformed pairing input. Check the QR or use manual entry.";
        }
    }
}
