package com.bethanysbakery.admin.feature.devices;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.AdminDeviceSummary;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;
import com.bethanysbakery.admin.feature.login.LoginActivity;
import com.bethanysbakery.admin.MainActivity;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** Device list and revocation. Current device is badged and can only be revoked via unpair. */
@AndroidEntryPoint
public final class DevicesActivity extends ComponentActivity {

    @Inject AuthRepository session;
    @Inject PairedDeviceStore store;
    private DevicesViewModel viewModel;
    private DeviceAdapter adapter;
    private String pendingDeviceId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_devices);
        viewModel = new ViewModelProvider(this).get(DevicesViewModel.class);

        ListView list = findViewById(R.id.deviceList);
        adapter = new DeviceAdapter(this);
        list.setAdapter(adapter);

        findViewById(R.id.refreshButton).setOnClickListener(v -> viewModel.loadDevices());

        viewModel.getState().observe(this, state -> {
            if (state == null) return;
            adapter.setDevices(state.getDevices(), currentDeviceId());
            if (state.getError() != null && !state.getError().isEmpty()) {
                Toast.makeText(this, state.getError(), Toast.LENGTH_LONG).show();
            }
            if (state.getPendingRevokeDeviceId() != null
                    && !state.getPendingRevokeDeviceId().equals(pendingDeviceId)) {
                pendingDeviceId = state.getPendingRevokeDeviceId();
                showRevokeConfirm(state.isPendingRevokeIsCurrent());
            }
        });

        viewModel.getUnpaired().observe(this, unpaired -> {
            if (Boolean.TRUE.equals(unpaired)) {
                startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.loadDevices();
    }

    private String currentDeviceId() {
        com.bethanysbakery.admin.core.storage.PairedDevice paired = store.load();
        return paired == null ? null : paired.getDeviceId();
    }

    private void showRevokeConfirm(boolean isCurrent) {
        new AlertDialog.Builder(this)
                .setTitle(isCurrent ? "Revoke this device?" : "Revoke device?")
                .setMessage(isCurrent
                        ? "This removes this device's pairing and tokens. You will need to re-pair to sign in again."
                        : "This device will be removed from your account and lose access.")
                .setPositiveButton(isCurrent ? "Unpair" : "Revoke", (d, w) -> {
                    pendingDeviceId = null;
                    viewModel.onRevokeConfirmed();
                })
                .setNegativeButton("Cancel", (d, w) -> {
                    pendingDeviceId = null;
                    viewModel.onRevokeCancelled();
                })
                .setCancelable(false)
                .show();
    }

    private static final class DeviceAdapter extends ArrayAdapter<AdminDeviceSummary> {
        private final SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        private String currentDeviceId;

        DeviceAdapter(DevicesActivity activity) {
            super(activity, 0);
        }

        void setDevices(List<AdminDeviceSummary> devices, String currentDeviceId) {
            this.currentDeviceId = currentDeviceId;
            clear();
            if (devices != null) addAll(devices);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext())
                        .inflate(R.layout.item_device, parent, false);
            }
            AdminDeviceSummary device = getItem(position);
            TextView name = convertView.findViewById(R.id.deviceName);
            TextView detail = convertView.findViewById(R.id.deviceDetail);
            TextView badge = convertView.findViewById(R.id.deviceBadge);
            Button revoke = convertView.findViewById(R.id.deviceRevoke);

            if (device != null) {
                name.setText(device.name);
                StringBuilder d = new StringBuilder();
                d.append(device.platform).append(" \u2022 ").append(device.status);
                if (device.pairedAt != null) d.append(" \u2022 paired ").append(format(device.pairedAt));
                if (device.lastSeenAt != null) d.append(" \u2022 seen ").append(format(device.lastSeenAt));
                if (device.appVersion != null) d.append(" \u2022 app ").append(device.appVersion);
                detail.setText(d.toString());
                boolean current = currentDeviceId != null && currentDeviceId.equals(device.id);
                badge.setVisibility(current ? View.VISIBLE : View.GONE);
                revoke.setVisibility(current ? View.GONE : View.VISIBLE);
                revoke.setOnClickListener(v -> {
                    DevicesActivity activity = (DevicesActivity) getContext();
                    activity.viewModel.onRevokeClicked(device.id, current);
                });
            }
            return convertView;
        }

        private String format(String instant) {
            try {
                return df.format(java.time.Instant.parse(instant).toEpochMilli());
            } catch (Exception e) {
                return instant;
            }
        }
    }
}
