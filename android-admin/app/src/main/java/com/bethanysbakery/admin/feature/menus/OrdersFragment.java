package com.bethanysbakery.admin.feature.menus;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bethanysbakery.admin.R;

/**
 * Orders tab placeholder. Full order management (accept/ready/complete) is owned by a later
 * phase; this tab reserves the bottom-nav slot and opens the Menus editor as a convenient path.
 */
public class OrdersFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_orders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TextView hint = view.findViewById(R.id.ordersHint);
        if (hint != null) {
            hint.setText(R.string.orders_placeholder);
        }
    }
}
