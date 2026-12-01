package com.bethanysbakery.admin.feature.login;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.MainActivity;
import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.security.CertificateExpiryChecker;
import com.bethanysbakery.admin.core.ui.components.CertificateStatusBadgeView;

import java.time.Instant;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class PostPairingActivity extends ComponentActivity {

    public static final String EXTRA_DEVICE_ID = "deviceId";
    public static final String EXTRA_CERT_EXPIRY = "certificateExpiresAt";

    private PostPairingViewModel viewModel;
    private TextView deviceIdView;
    private CertificateStatusBadgeView badge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_post_pairing);

        String deviceId = getIntent().getStringExtra(EXTRA_DEVICE_ID);
        long expiry = getIntent().getLongExtra(EXTRA_CERT_EXPIRY, 0L);
        deviceIdView = findViewById(R.id.deviceId);
        badge = findViewById(R.id.certificateBadge);

        viewModel = new ViewModelProvider(this).get(PostPairingViewModel.class);
        viewModel.initialise(deviceId, expiry);
        viewModel.getState().observe(this, state -> {
            if (state == null) return;
            deviceIdView.setText("Device ID: " + state.getDeviceId());
            badge.setStatus(CertificateExpiryChecker.status(Instant.ofEpochSecond(state.getCertificateExpiresAt())));
        });
        viewModel.getUnpaired().observe(this, unpaired -> {
            if (!Boolean.TRUE.equals(unpaired)) return;
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        Button unpairButton = findViewById(R.id.unpairButton);
        unpairButton.setOnClickListener(view -> new AlertDialog.Builder(this)
                .setTitle("Unpair device?")
                .setMessage("This removes the certificate, API key, and tokens from this device.")
                .setPositiveButton("Unpair", (dialog, which) -> viewModel.unpairDevice())
                .setNegativeButton("Cancel", null)
                .show());
    }
}
