package com.bethanysbakery.admin.feature.menus;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.feature.notifications.NotificationQueueActivity;

/** Settings tab; currently exposes the admin notification queue. */
public final class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.settingsNotifications).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NotificationQueueActivity.class)));
    }
}
