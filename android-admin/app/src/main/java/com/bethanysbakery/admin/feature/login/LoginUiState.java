package com.bethanysbakery.admin.feature.login;

public final class LoginUiState {
    private final String email;
    private final String password;
    private final String totpCode;
    private final String recoveryCode;
    private final boolean passwordVisible;
    private final boolean loggingIn;
    private final String error;
    private final boolean submitEnabled;

    public LoginUiState(String email, String password, String totpCode, String recoveryCode,
                        boolean passwordVisible, boolean loggingIn, String error, boolean submitEnabled) {
        this.email = email == null ? "" : email;
        this.password = password == null ? "" : password;
        this.totpCode = totpCode == null ? "" : totpCode;
        this.recoveryCode = recoveryCode == null ? "" : recoveryCode;
        this.passwordVisible = passwordVisible;
        this.loggingIn = loggingIn;
        this.error = error;
        this.submitEnabled = submitEnabled;
    }

    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public String getTotpCode() { return totpCode; }
    public String getRecoveryCode() { return recoveryCode; }
    public boolean isPasswordVisible() { return passwordVisible; }
    public boolean isLoggingIn() { return loggingIn; }
    public String getError() { return error; }
    public boolean isSubmitEnabled() { return submitEnabled; }

    public LoginUiState with(String email, String password, String totpCode, String recoveryCode) {
        return new LoginUiState(email, password, totpCode, recoveryCode, passwordVisible, loggingIn, error,
                submitEnabled(email, password, totpCode, recoveryCode));
    }

    public LoginUiState withPasswordVisible(boolean visible) {
        return new LoginUiState(email, password, totpCode, recoveryCode, visible, loggingIn, error, submitEnabled);
    }

    public LoginUiState withLogin(boolean loggingIn, String error) {
        return new LoginUiState(email, password, totpCode, recoveryCode, passwordVisible, loggingIn, error,
                submitEnabled(email, password, totpCode, recoveryCode) && !loggingIn);
    }

    private static boolean submitEnabled(String email, String password, String totpCode, String recoveryCode) {
        boolean hasIdent = email != null && !email.trim().isEmpty()
                && password != null && !password.trim().isEmpty();
        boolean hasCode = (totpCode != null && !totpCode.trim().isEmpty())
                || (recoveryCode != null && !recoveryCode.trim().isEmpty());
        return hasIdent && hasCode;
    }
}
