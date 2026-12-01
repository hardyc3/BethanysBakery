package com.bethanysbakery.admin.feature.pairing;

public final class PairingUiState {
    private final String pairUrl;
    private final String apiUrl;
    private final String code;
    private final boolean scanning;
    private final boolean pairing;
    private final boolean manual;
    private final String message;

    public PairingUiState(String pairUrl, String apiUrl, String code, boolean scanning,
                          boolean pairing, boolean manual, String message) {
        this.pairUrl = pairUrl;
        this.apiUrl = apiUrl;
        this.code = code;
        this.scanning = scanning;
        this.pairing = pairing;
        this.manual = manual;
        this.message = message;
    }

    public PairingUiState(String pairUrl, String apiUrl) {
        this(pairUrl, apiUrl, "", false, false, false, null);
    }

    public String getPairUrl() { return pairUrl; }
    public String getApiUrl() { return apiUrl; }
    public String getCode() { return code; }
    public boolean isScanning() { return scanning; }
    public boolean isPairing() { return pairing; }
    public boolean isShowManual() { return manual; }
    public String getMessage() { return message; }

    public PairingUiState with(String pairUrl, String apiUrl, String code, Boolean scanning,
                               Boolean pairing, Boolean manual, String message, boolean clearMessage) {
        return new PairingUiState(
                pairUrl == null ? this.pairUrl : pairUrl,
                apiUrl == null ? this.apiUrl : apiUrl,
                code == null ? this.code : code,
                scanning == null ? this.scanning : scanning,
                pairing == null ? this.pairing : pairing,
                manual == null ? this.manual : manual,
                clearMessage ? null : (message != null ? message : this.message));
    }

    public PairingUiState withMessage(String message) {
        return with(null, null, null, null, null, null, message, false);
    }
}
