package com.bethanysbakery.admin.feature.menus;

import android.content.Intent;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.BuildConfig;
import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.feature.config.PublicConfig;
import com.bethanysbakery.admin.feature.menus.MenuEditorViewModel.EditorUiState;
import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiError;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Baker overview (home/dashboard). Shows the published weekly menu card with bake days, Live badge,
 * and Edit menu / Share link actions, plus "+ Create next week's menu" when no menu exists.
 */
@AndroidEntryPoint
public class OverviewFragment extends Fragment {

    private MenusViewModel menusViewModel;
    private MenuEditorViewModel editorViewModel;
    private OrdersViewModel ordersViewModel;
    @Inject AdminApi adminApi;
    @Inject Executor background;

    private TextView weekLabel;
    private TextView weekTitle;
    private TextView bakeDays;
    private TextView liveBadgeContainer;
    private Button editMenuButton;
    private Button shareLinkButton;
    private Button createMenuButton;
    private TextView emptyState;

    private Menu currentMenu;
    private TextView snapshotDate;
    private TextView snapshotOrders;
    private TextView snapshotItems;
    private TextView snapshotTotal;
    private TextView snapshotStatus;
    private TextView nextPickupText;
    private LinearLayout capacityContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_overview, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        menusViewModel = new ViewModelProvider(this).get(MenusViewModel.class);
        editorViewModel = new ViewModelProvider(this).get(MenuEditorViewModel.class);
        ordersViewModel = new ViewModelProvider(this).get(OrdersViewModel.class);

        weekLabel = view.findViewById(R.id.weekLabel);
        weekTitle = view.findViewById(R.id.weekTitle);
        bakeDays = view.findViewById(R.id.bakeDays);
        liveBadgeContainer = view.findViewById(R.id.liveBadgeContainer);
        editMenuButton = view.findViewById(R.id.editMenuButton);
        shareLinkButton = view.findViewById(R.id.shareLinkButton);
        createMenuButton = view.findViewById(R.id.createMenuButton);
        emptyState = view.findViewById(R.id.emptyState);
        snapshotDate = view.findViewById(R.id.snapshotDate);
        snapshotOrders = view.findViewById(R.id.snapshotOrders);
        snapshotItems = view.findViewById(R.id.snapshotItems);
        snapshotTotal = view.findViewById(R.id.snapshotTotal);
        snapshotStatus = view.findViewById(R.id.snapshotStatus);
        nextPickupText = view.findViewById(R.id.nextPickupText);
        capacityContainer = view.findViewById(R.id.capacityContainer);

        editMenuButton.setOnClickListener(v -> openEditor());
        shareLinkButton.setOnClickListener(v -> shareLink());
        createMenuButton.setOnClickListener(v -> createMenu());
        snapshotDate.setOnClickListener(v -> chooseSnapshotDate());
        view.findViewById(R.id.viewPickupOrders).setOnClickListener(v -> {
            if (getActivity() instanceof BakeryShellActivity) {
                ((BakeryShellActivity) getActivity()).showOrders(
                        ordersViewModel.getLastState().date);
            }
        });
        view.findViewById(R.id.viewOverviewBakeList).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), BakeListActivity.class);
            intent.putExtra(BakeListActivity.EXTRA_DATE, ordersViewModel.getLastState().date);
            startActivity(intent);
        });

        menusViewModel.getState().observe(getViewLifecycleOwner(), this::renderMenusList);
        editorViewModel.getState().observe(getViewLifecycleOwner(), this::render);
        ordersViewModel.getState().observe(getViewLifecycleOwner(), this::renderOperations);

        menusViewModel.setFilter(null);
        ordersViewModel.load();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh when the overview comes to the front so a just-published menu appears.
        if (menusViewModel != null) {
            menusViewModel.setFilter(null);
        }
        if (ordersViewModel != null) ordersViewModel.load();
    }

    private void renderOperations(OrdersViewModel.UiState state) {
        snapshotDate.setText(formatDate(state.date));
        long orders = state.summary == null ? state.orders.size()
                : state.summary.pending + state.summary.accepted + state.summary.ready
                + state.summary.completed;
        snapshotOrders.setText(getString(R.string.orders_count, orders));
        long itemCount = 0;
        if (state.bakeList != null && state.bakeList.items != null) {
            for (OrderModels.BakeListItem item : state.bakeList.items) {
                itemCount += item.totalQuantity;
            }
        }
        snapshotItems.setText(getString(R.string.items_to_bake, itemCount));
        long totalCents = 0;
        for (OrderModels.AdminOrder order : state.orders) {
            if ("PENDING".equals(order.status) || "ACCEPTED".equals(order.status)
                    || "READY".equals(order.status) || "COMPLETED".equals(order.status)) {
                totalCents += order.totalCents;
            }
        }
        snapshotTotal.setText(getString(R.string.order_total,
                String.format(Locale.US, "$%.2f", totalCents / 100.0)));
        snapshotStatus.setText(state.error == null ? "" : errorText(state.error));
        renderCapacity(state.menu);
        renderNextPickup(state.orders);
    }

    private void chooseSnapshotDate() {
        LocalDate selected = LocalDate.parse(ordersViewModel.getLastState().date);
        new DatePickerDialog(requireContext(), (picker, year, month, day) ->
                ordersViewModel.setDate(LocalDate.of(year, month + 1, day).toString()),
                selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth())
                .show();
    }

    private void renderCapacity(Menu menu) {
        capacityContainer.removeAllViews();
        MenuDate selected = null;
        if (menu != null && menu.dates != null) {
            String selectedDate = ordersViewModel.getLastState().date;
            for (MenuDate date : menu.dates) {
                if (selectedDate.equals(date.bakeDate)) {
                    selected = date;
                    break;
                }
            }
        }
        if (selected == null || selected.offerings == null || selected.offerings.isEmpty()) {
            addCapacityText(getString(R.string.no_capacity_items));
            return;
        }
        for (Offering offering : selected.offerings) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 8, 0, 8);
            if (offering.photo != null) {
                ImageView image = new ImageView(requireContext());
                image.setContentDescription(offering.name);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int size = dp(64);
                row.addView(image, new LinearLayout.LayoutParams(size, size));
                RemoteImageLoader.load(image, offering.photo, adminApi, background);
            }
            TextView detail = new TextView(requireContext());
            int ordered = offering.reservedCount == null ? 0 : offering.reservedCount;
            if (offering.quantityLimit == null) {
                detail.setText(getString(R.string.capacity_no_limit, offering.name, ordered));
            } else {
                int remaining = Math.max(0, offering.quantityLimit - ordered);
                detail.setText(remaining == 0
                        ? getString(R.string.capacity_sold_out, offering.name)
                        : getString(R.string.capacity_progress, offering.name, ordered,
                        offering.quantityLimit, remaining));
            }
            detail.setTextSize(14);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            params.gravity = android.view.Gravity.CENTER_VERTICAL;
            row.addView(detail, params);
            capacityContainer.addView(row);
        }
    }

    private void renderNextPickup(List<OrderModels.AdminOrder> orders) {
        List<OrderModels.AdminOrder> upcoming = new ArrayList<>();
        for (OrderModels.AdminOrder order : orders) {
            if (("PENDING".equals(order.status) || "ACCEPTED".equals(order.status)
                    || "READY".equals(order.status)) && order.pickupWindow != null) {
                upcoming.add(order);
            }
        }
        upcoming.sort(Comparator.comparing(order -> order.pickupWindow.startAt,
                Comparator.nullsLast(String::compareTo)));
        if (upcoming.isEmpty()) {
            nextPickupText.setText(R.string.next_pickup_none);
            return;
        }
        OrderModels.AdminOrder first = upcoming.get(0);
        int count = 0;
        for (OrderModels.AdminOrder order : upcoming) {
            if (samePickup(order, first)) count++;
        }
        String time = first.pickupWindow.label;
        if (first.pickupWindow.startAt != null) {
            try {
                time = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
                        .withZone(ZoneId.of("America/Denver"))
                        .format(Instant.parse(first.pickupWindow.startAt));
            } catch (RuntimeException ignored) {
                // Preserve server-provided label when timestamp cannot be parsed.
            }
        }
        nextPickupText.setText(getString(R.string.next_pickup,
                formatDate(ordersViewModel.getLastState().date), time, count));
    }

    private boolean samePickup(OrderModels.AdminOrder left, OrderModels.AdminOrder right) {
        return left.pickupWindow.id != null
                && left.pickupWindow.id.equals(right.pickupWindow.id);
    }

    private void addCapacityText(String value) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        capacityContainer.addView(text);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String formatDate(String value) {
        try {
            return DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
                    .format(LocalDate.parse(value)) + "  \u2304";
        } catch (RuntimeException ignored) {
            return value;
        }
    }

    private String errorText(ApiError error) {
        return error.getDetail() == null ? error.getTitle() : error.getDetail();
    }

    private void renderMenusList(MenusViewModel.UiState state) {
        if (state.menus == null || state.menus.isEmpty()) {
            currentMenu = null;
            render(editorViewModel.getLastState());
            return;
        }
        Menu published = null;
        for (MenuSummary summary : state.menus) {
            if (summary.status == MenuStatus.PUBLISHED) {
                published = summaryToMenu(summary);
                break;
            }
        }
        currentMenu = published;
        render(editorViewModel.getLastState());
    }

    private Menu summaryToMenu(MenuSummary summary) {
        java.util.List<MenuDate> dates = new java.util.ArrayList<>();
        if (summary.dates != null) {
            for (String bakeDate : summary.dates) {
                dates.add(new MenuDate(null, summary.id, bakeDate, null, null, null, null,
                        java.util.Collections.emptyList(), java.util.Collections.emptyList(),
                        null));
            }
        }
        return new Menu(summary.id, summary.title, null, summary.status, null, null, null,
                summary.publishedAt, null, null, dates, null, null, summary.updatedAt);
    }

    private void render(EditorUiState state) {
        boolean hasMenu = currentMenu != null;

        emptyState.setVisibility(hasMenu ? View.GONE : View.VISIBLE);
        createMenuButton.setVisibility(hasMenu ? View.GONE : View.VISIBLE);

        if (!hasMenu) {
            return;
        }

        Menu menu = currentMenu;
        weekTitle.setText(menu.title == null || menu.title.isEmpty()
                ? getString(R.string.this_weeks_menu) : menu.title);
        bakeDays.setText(bakeDaysSummary(menu));
        boolean live = menu.isPublished();
        liveBadgeContainer.setVisibility(live ? View.VISIBLE : View.GONE);
        liveBadgeContainer.setText(live ? R.string.live : R.string.status_draft);
        weekLabel.setText(weekLabel(menu));

        editMenuButton.setVisibility(View.VISIBLE);
        shareLinkButton.setVisibility(live ? View.VISIBLE : View.GONE);
    }

    private String weekLabel(Menu menu) {
        java.time.LocalDate date = MenuDateUtils.parseLocalDate(
                menu.dates == null || menu.dates.isEmpty()
                        ? null : menu.dates.get(0).bakeDate);
        if (date == null) return "";
        return MenuDateUtils.weekLabel(date);
    }

    private String bakeDaysSummary(Menu menu) {
        if (menu.dates == null || menu.dates.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < menu.dates.size(); i++) {
            if (i > 0) sb.append("  ·  ");
            MenuDate date = menu.dates.get(i);
            java.time.LocalDate d = MenuDateUtils.parseLocalDate(date.bakeDate);
            sb.append(d == null ? date.bakeDate : MenuDateUtils.dayFullLabel(d));
        }
        return sb.toString();
    }

    private void openEditor() {
        if (currentMenu == null) return;
        Intent intent = new Intent(requireContext(), MenuEditorActivity.class);
        intent.putExtra(MenuEditorActivity.EXTRA_MENU_ID, currentMenu.id);
        startActivity(intent);
    }

    private void shareLink() {
        if (currentMenu == null) return;
        String url = publicMenuUrl() + currentMenu.id;
        android.content.Intent share = new android.content.Intent(
                android.content.Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(android.content.Intent.EXTRA_TEXT, url);
        startActivity(android.content.Intent.createChooser(share, getString(R.string.share_menu)));
    }

    private String publicMenuUrl() {
        return android.net.Uri.parse(BuildConfig.APP_ADMIN_API_URL)
                .buildUpon()
                .clearQuery()
                .fragment(null)
                .path("/menu/")
                .build()
                .toString();
    }

    private void createMenu() {
        Intent intent = new Intent(requireContext(), MenuEditorActivity.class);
        intent.putExtra(MenuEditorActivity.EXTRA_CREATE_NEW, true);
        startActivity(intent);
    }
}
