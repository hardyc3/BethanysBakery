package com.bethanysbakery.admin.feature.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.core.network.AdminProfile;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.feature.devices.DevicesActivity;
import com.bethanysbakery.admin.feature.login.LoginActivity;

import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** Home placeholder: signed-in admin name, logout, and device management. */
@AndroidEntryPoint
public final class HomeActivity extends ComponentActivity {
    private static final long ME_STALE_MS = 5 * 60 * 1000;

    @Inject AuthRepository session;
    private HomeViewModel viewModel;

    private TextView adminName;
    private Button logoutButton;
    private Button devicesButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        adminName = findViewById(R.id.adminName);
        logoutButton = findViewById(R.id.logoutButton);
        devicesButton = findViewById(R.id.devicesButton);

        logoutButton.setOnClickListener(v -> viewModel.onLogoutClicked());
        devicesButton.setOnClickListener(v ->
                startActivity(new Intent(this, DevicesActivity.class)));

        viewModel.getState().observe(this, state -> {
            if (state == null) return;
            adminName.setText(state.getAdminName().isEmpty() ? "Admin" : state.getAdminName());
            boolean out = state.isLoggingOut();
            logoutButton.setEnabled(!out);
            devicesButton.setEnabled(!out);
            if (out) {
                startActivity(new Intent(this, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });

        session.signedOut().observe(this, signedOut -> {
            if (Boolean.TRUE.equals(signedOut)) {
                startActivity(new Intent(this, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!session.hasSession()) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        if (System.currentTimeMillis() - session.lastMeCheck() > ME_STALE_MS) {
            Executors.newSingleThreadExecutor().execute(() -> {
                ApiCallResult<AdminProfile> me = session.me();
                if (me instanceof ApiCallResult.Success) {
                    session.setLastMeCheck(System.currentTimeMillis());
                    AdminProfile profile = ((ApiCallResult.Success<AdminProfile>) me).getValue();
                    if (profile != null) viewModel.setProfile(profile);
                } else {
                    session.signOut();
                }
            });
        }
    }
}
