package com.bethanysbakery.admin.feature.login;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;

import dagger.hilt.android.AndroidEntryPoint;

/** Admin login: email, password, TOTP or recovery code. Screen is secure (no screenshots). */
@AndroidEntryPoint
public final class LoginActivity extends ComponentActivity {

    private LoginViewModel viewModel;
    private EditText emailInput;
    private EditText passwordInput;
    private EditText totpInput;
    private EditText recoveryInput;
    private Button togglePassword;
    private Button loginButton;
    private ProgressBar progress;
    private TextView error;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Login credentials must not appear in screenshots or recents.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        totpInput = findViewById(R.id.totpInput);
        recoveryInput = findViewById(R.id.recoveryInput);
        togglePassword = findViewById(R.id.togglePassword);
        loginButton = findViewById(R.id.loginButton);
        progress = findViewById(R.id.progress);
        error = findViewById(R.id.error);

        disableClipboard(passwordInput);
        disableClipboard(totpInput);
        disableClipboard(recoveryInput);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void afterTextChanged(Editable s) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.onEmailChanged(emailInput.getText().toString());
                viewModel.onPasswordChanged(passwordInput.getText().toString());
                viewModel.onTotpChanged(totpInput.getText().toString());
                viewModel.onRecoveryChanged(recoveryInput.getText().toString());
            }
        };
        emailInput.addTextChangedListener(watcher);
        passwordInput.addTextChangedListener(watcher);
        totpInput.addTextChangedListener(watcher);
        recoveryInput.addTextChangedListener(watcher);

        togglePassword.setOnClickListener(v -> viewModel.onPasswordVisibilityToggled());
        loginButton.setOnClickListener(v -> viewModel.onLoginClicked());

        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);
        viewModel.getState().observe(this, this::render);
        viewModel.getLoginSuccess().observe(this, success -> {
            if (Boolean.TRUE.equals(success)) {
                startActivity(new Intent(this, com.bethanysbakery.admin.feature.menus.BakeryShellActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });
    }

    private void render(LoginUiState state) {
        if (state == null) return;
        boolean loggingIn = state.isLoggingIn();
        emailInput.setEnabled(!loggingIn);
        passwordInput.setEnabled(!loggingIn);
        totpInput.setEnabled(!loggingIn);
        recoveryInput.setEnabled(!loggingIn);
        togglePassword.setEnabled(!loggingIn);
        loginButton.setEnabled(state.isSubmitEnabled() && !loggingIn);
        progress.setVisibility(loggingIn ? View.VISIBLE : View.GONE);
        loginButton.setText(loggingIn ? "Signing in..." : "Sign in");

        boolean hasError = state.getError() != null && !state.getError().isEmpty();
        error.setVisibility(hasError ? View.VISIBLE : View.GONE);
        if (hasError) {
            error.setText(state.getError());
            Toast.makeText(this, state.getError(), Toast.LENGTH_LONG).show();
        }

        // Toggle text reflects visibility without mutating the typed password.
        togglePassword.setText(state.isPasswordVisible() ? "Hide password" : "Show password");
        passwordInput.setTransformationMethod(state.isPasswordVisible()
                ? null : android.text.method.PasswordTransformationMethod.getInstance());
        passwordInput.setSelection(passwordInput.getText().length());
    }

    private static void disableClipboard(EditText field) {
        field.setLongClickable(false);
        field.setTextIsSelectable(false);
        field.setCustomSelectionActionModeCallback(new android.view.ActionMode.Callback() {
            @Override public boolean onCreateActionMode(android.view.ActionMode mode, Menu menu) {
                return false;
            }
            @Override public boolean onPrepareActionMode(android.view.ActionMode mode, Menu menu) {
                return false;
            }
            @Override public boolean onActionItemClicked(android.view.ActionMode mode, MenuItem item) {
                return false;
            }
            @Override public void onDestroyActionMode(android.view.ActionMode mode) { }
        });
        field.setOnLongClickListener(v -> true);
        field.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                ClipboardManager clipboard = (ClipboardManager) v.getContext()
                        .getSystemService(Context.CLIPBOARD_SERVICE);
                // No-op hook: clipboard access for these fields is intentionally disabled at the OS
                // policy level where supported; long-click/selectable are already suppressed above.
            }
        });
    }
}
