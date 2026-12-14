package com.bethanysbakery.admin.feature.menus;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.ApiError;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public final class BakeListActivity extends ComponentActivity {
    public static final String EXTRA_DATE = "bakeDate";

    private OrdersViewModel viewModel;
    private Button dateButton;
    private Button refreshButton;
    private TextView status;
    private TextView orderCount;
    private LinearLayout items;
    private String date;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bake_list);
        date = getIntent().getStringExtra(EXTRA_DATE);
        if (date == null) date = LocalDate.now(java.time.ZoneId.of("America/Denver")).toString();
        dateButton = findViewById(R.id.bakeListDate);
        refreshButton = findViewById(R.id.bakeListRefresh);
        status = findViewById(R.id.bakeListStatus);
        orderCount = findViewById(R.id.bakeOrderCount);
        items = findViewById(R.id.bakeItems);
        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        dateButton.setOnClickListener(v -> chooseDate());
        refreshButton.setOnClickListener(v -> viewModel.loadBakeList(date));
        viewModel.getBakeListState().observe(this, this::render);
        viewModel.loadBakeList(date);
    }

    private void chooseDate() {
        LocalDate selected = LocalDate.parse(date);
        new DatePickerDialog(this, (picker, year, month, day) -> {
            date = LocalDate.of(year, month + 1, day).toString();
            viewModel.loadBakeList(date);
        }, selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth()).show();
    }

    private void render(OrdersViewModel.BakeListState state) {
        date = state.date;
        dateButton.setText(formatDate(date));
        refreshButton.setEnabled(!state.loading);
        status.setText(state.error == null ? "" : errorText(state.error));
        items.removeAllViews();
        if (state.bakeList == null) return;
        orderCount.setText(getString(R.string.bake_order_count, state.bakeList.orderCount));
        if (state.bakeList.items == null || state.bakeList.items.isEmpty()) {
            addText(getString(R.string.empty_bake_list), 15, false);
            return;
        }
        for (OrderModels.BakeListItem item : state.bakeList.items) {
            addText(getString(R.string.bake_item_quantity, item.totalQuantity, item.itemName),
                    17, true);
            if (item.options != null) {
                for (OrderModels.BakeListOptionCount option : item.options) {
                    addText(getString(R.string.bake_option,
                            option.groupName + " \u00b7 " + option.optionName, option.count),
                            14, false);
                }
            }
        }
    }

    private void addText(String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setPadding(0, 8, 0, 8);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        items.addView(text);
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
}
