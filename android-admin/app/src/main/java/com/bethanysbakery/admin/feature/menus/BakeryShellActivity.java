package com.bethanysbakery.admin.feature.menus;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentTransaction;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.session.AuthRepository;
import com.bethanysbakery.admin.feature.login.LoginActivity;

import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Main shell after sign-in. Bottom navigation: Overview / Menus / Orders / Settings. Each tab is a
 * fragment swapped into the container. The shell owns session validity and routes to login on
 * sign-out.
 */
@AndroidEntryPoint
public final class BakeryShellActivity extends FragmentActivity {

    private static final int TAB_OVERVIEW = 0;
    private static final int TAB_MENUS = 1;
    private static final int TAB_ORDERS = 2;
    private static final int TAB_SETTINGS = 3;

    @Inject AuthRepository session;

    private int currentTab = -1;
    private String requestedOrdersDate;
    private FrameLayout container;
    private LinearLayout bottomNav;
    private Button[] tabButtons = new Button[4];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bakery_shell);

        container = findViewById(R.id.container);
        bottomNav = findViewById(R.id.bottom_nav);
        tabButtons[TAB_OVERVIEW] = findViewById(R.id.tabOverview);
        tabButtons[TAB_MENUS] = findViewById(R.id.tabMenus);
        tabButtons[TAB_ORDERS] = findViewById(R.id.tabOrders);
        tabButtons[TAB_SETTINGS] = findViewById(R.id.tabSettings);

        tabButtons[TAB_OVERVIEW].setOnClickListener(v -> switchTab(TAB_OVERVIEW));
        tabButtons[TAB_MENUS].setOnClickListener(v -> switchTab(TAB_MENUS));
        tabButtons[TAB_ORDERS].setOnClickListener(v -> switchTab(TAB_ORDERS));
        tabButtons[TAB_SETTINGS].setOnClickListener(v -> switchTab(TAB_SETTINGS));

        if (savedInstanceState == null) {
            switchTab(TAB_OVERVIEW);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!session.hasSession()) {
            startActivity(new android.content.Intent(this, LoginActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
    }

    private void switchTab(int tab) {
        if (currentTab == tab) return;
        currentTab = tab;
        updateTabButtonStates();
        Fragment fragment;
        switch (tab) {
            case TAB_MENUS:
                fragment = new MenusFragment();
                break;
            case TAB_ORDERS:
                fragment = new OrdersFragment();
                if (requestedOrdersDate != null) {
                    Bundle args = new Bundle();
                    args.putString(OrdersFragment.ARG_DATE, requestedOrdersDate);
                    fragment.setArguments(args);
                    requestedOrdersDate = null;
                }
                break;
            case TAB_SETTINGS:
                fragment = new SettingsFragment();
                break;
            case TAB_OVERVIEW:
            default:
                fragment = new OverviewFragment();
                break;
        }

        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();
        tx.replace(R.id.container, fragment);
        tx.commitAllowingStateLoss();
    }

    public void showOrders(String date) {
        requestedOrdersDate = date;
        switchTab(TAB_ORDERS);
    }

    private void updateTabButtonStates() {
        for (int i = 0; i < tabButtons.length; i++) {
            boolean active = i == currentTab;
            tabButtons[i].setSelected(active);
            tabButtons[i].setEnabled(!active);
        }
    }

}
