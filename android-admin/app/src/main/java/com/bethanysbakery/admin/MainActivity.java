package com.bethanysbakery.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.feature.login.PostPairingActivity;
import com.bethanysbakery.admin.feature.pairing.PairingEffect;
import com.bethanysbakery.admin.feature.pairing.PairingUiState;
import com.bethanysbakery.admin.feature.pairing.PairingViewModel;

import java.util.concurrent.atomic.AtomicBoolean;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class MainActivity extends ComponentActivity {

    private static final int REQUEST_SCAN = 1001;

    private PairingViewModel viewModel;
    private EditText pairUrlInput;
    private EditText apiUrlInput;
    private EditText codeInput;
    private Button scanButton;
    private Button manualToggle;
    private View manualFields;
    private ProgressBar progress;
    private TextView message;
    private View configuredEndpoints;
    private TextView pairUrlValue;
    private TextView apiUrlValue;
    private final AtomicBoolean scannedResultHandled = new AtomicBoolean(true);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Pairing codes and device secrets must not appear in screenshots or recents.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_pairing);

        viewModel = new ViewModelProvider(this).get(PairingViewModel.class);
        pairUrlInput = findViewById(R.id.pairUrlInput);
        apiUrlInput = findViewById(R.id.apiUrlInput);
        codeInput = findViewById(R.id.codeInput);
        scanButton = findViewById(R.id.scanButton);
        manualToggle = findViewById(R.id.manualToggle);
        manualFields = findViewById(R.id.manualFields);
        progress = findViewById(R.id.progress);
        message = findViewById(R.id.message);
        configuredEndpoints = findViewById(R.id.configuredEndpoints);
        pairUrlValue = findViewById(R.id.pairUrlValue);
        apiUrlValue = findViewById(R.id.apiUrlValue);

        pairUrlInput.addTextChangedListener(fieldChanged(true, false, false));
        apiUrlInput.addTextChangedListener(fieldChanged(false, true, false));
        codeInput.addTextChangedListener(fieldChanged(false, false, true));

        scanButton.setOnClickListener(view -> {
            viewModel.onScanClicked();
            scannedResultHandled.set(false);
            startActivityForResult(new Intent(this, QrScannerActivity.class), REQUEST_SCAN);
        });
        manualToggle.setOnClickListener(view -> viewModel.onManualToggled());
        findViewById(R.id.pairButton).setOnClickListener(view -> viewModel.onManualSubmit());

        viewModel.getState().observe(this, this::render);
        viewModel.getEffect().observe(this, effect -> {
            if (!(effect instanceof PairingEffect.Paired) || scannedResultHandled.getAndSet(true)) return;
            PairingEffect.Paired paired = (PairingEffect.Paired) effect;
            Intent intent = new Intent(this, PostPairingActivity.class);
            intent.putExtra(PostPairingActivity.EXTRA_DEVICE_ID, paired.getDeviceId());
            intent.putExtra(PostPairingActivity.EXTRA_CERT_EXPIRY, paired.getCertificateExpiresAt());
            startActivity(intent);
            finish();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SCAN || scannedResultHandled.getAndSet(true)) return;
        if (resultCode == RESULT_OK && data != null) {
            String payload = data.getStringExtra(QrScannerActivity.EXTRA_QR_PAYLOAD);
            if (payload != null) {
                viewModel.onQrScanned(payload);
                return;
            }
        }
        viewModel.onScanCancelled();
    }

    private TextWatcher fieldChanged(boolean pairUrl, boolean apiUrl, boolean code) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void afterTextChanged(Editable s) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String value = s == null ? "" : s.toString();
                viewModel.onFieldChanged(pairUrl ? value : null,
                        apiUrl ? value : null,
                        code ? value : null);
            }
        };
    }

    private void render(PairingUiState state) {
        if (state == null) return;
        setTextIfDifferent(pairUrlInput, state.getPairUrl());
        setTextIfDifferent(apiUrlInput, state.getApiUrl());
        setTextIfDifferent(codeInput, state.getCode());
        manualToggle.setText(state.isShowManual() ? "Hide manual entry" : "Enter details manually");
        manualFields.setVisibility(state.isShowManual() ? View.VISIBLE : View.GONE);
        scanButton.setEnabled(!state.isPairing());
        manualToggle.setEnabled(!state.isPairing());
        pairUrlInput.setEnabled(!state.isPairing());
        apiUrlInput.setEnabled(!state.isPairing());
        codeInput.setEnabled(!state.isPairing());
        findViewById(R.id.pairButton).setEnabled(!state.isPairing());
        progress.setVisibility(state.isPairing() ? View.VISIBLE : View.GONE);
        configuredEndpoints.setVisibility(state.isPairing() ? View.GONE : View.VISIBLE);
        pairUrlValue.setText(state.getPairUrl());
        apiUrlValue.setText(state.getApiUrl());

        boolean hasMessage = state.getMessage() != null && !state.getMessage().isEmpty();
        message.setVisibility(View.GONE);
        if (hasMessage) {
            // Snackbar-equivalent transient message; ViewModel clears it after delivery.
            Toast.makeText(this, state.getMessage(), Toast.LENGTH_LONG).show();
            viewModel.onMessageShown();
        }
    }

    private static void setTextIfDifferent(EditText field, String value) {
        String next = value == null ? "" : value;
        if (!next.equals(field.getText().toString())) field.setText(next);
    }
}
