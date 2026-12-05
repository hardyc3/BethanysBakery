package com.bethanysbakery.admin.feature.menus;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import android.graphics.Typeface;
import android.text.TextUtils;

import com.bethanysbakery.admin.R;

/**
 * Menus tab: list of draft / published / cancelled menus with a filter, create action, and rows
 * showing title, week, status, dates, and updated time.
 */
public class MenusFragment extends Fragment {

    private MenusViewModel viewModel;

    private LinearLayout listContainer;
    private TextView emptyText;
    private Button createButton;
    private Button filterDraft;
    private Button filterPublished;
    private Button filterCancelled;
    private Button filterAll;

    private MenuStatus currentFilter = MenuStatus.DRAFT;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_menus, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(MenusViewModel.class);

        listContainer = view.findViewById(R.id.menuList);
        emptyText = view.findViewById(R.id.emptyText);
        createButton = view.findViewById(R.id.createButton);
        filterDraft = view.findViewById(R.id.filterDraft);
        filterPublished = view.findViewById(R.id.filterPublished);
        filterCancelled = view.findViewById(R.id.filterCancelled);
        filterAll = view.findViewById(R.id.filterAll);

        createButton.setOnClickListener(v -> createMenu());
        filterDraft.setOnClickListener(v -> setFilter(MenuStatus.DRAFT));
        filterPublished.setOnClickListener(v -> setFilter(MenuStatus.PUBLISHED));
        filterCancelled.setOnClickListener(v -> setFilter(MenuStatus.CANCELLED));
        filterAll.setOnClickListener(v -> setFilter(null));

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.loadMenus();
    }

    private void render(MenusViewModel.UiState state) {
        listContainer.removeAllViews();
        if (state.menus == null || state.menus.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            return;
        }
        emptyText.setVisibility(View.GONE);
        for (MenuSummary menu : state.menus) {
            listContainer.addView(newRow(menu));
        }
        updateFilterButtons(state.filter);
    }

    private void setFilter(MenuStatus filter) {
        currentFilter = filter;
        viewModel.setFilter(filter);
    }

    private void updateFilterButtons(MenuStatus filter) {
        boolean all = filter == null;
        setActive(filterDraft, MenuStatus.DRAFT, !all && filter == MenuStatus.DRAFT);
        setActive(filterPublished, MenuStatus.PUBLISHED, !all && filter == MenuStatus.PUBLISHED);
        setActive(filterCancelled, MenuStatus.CANCELLED, !all && filter == MenuStatus.CANCELLED);
        setActive(filterAll, null, all);
    }

    private void setActive(Button button, MenuStatus status, boolean active) {
        button.setSelected(active);
        button.setEnabled(!active);
    }

    private View newRow(MenuSummary menu) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setPadding(16, 12, 16, 12);

        TextView title = new TextView(requireContext());
        title.setText(menu.title == null || menu.title.isEmpty() ? getString(R.string.untitled_menu)
                : menu.title);
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView meta = new TextView(requireContext());
        String dates = menu.dates == null || menu.dates.isEmpty()
                ? getString(R.string.no_dates)
                : android.text.TextUtils.join(", ", menu.dates);
        meta.setText(menu.status + "  ·  " + dates + "  ·  updated " + updatedAgo(menu.updatedAt));
        meta.setTextSize(13);
        meta.setTextColor(0xFF6B3F2A);

        row.addView(title);
        row.addView(meta);

        row.setOnClickListener(v -> openEditor(menu.id));
        return row;
    }

    private String updatedAgo(String updatedAt) {
        if (updatedAt == null || updatedAt.isEmpty()) return getString(R.string.unknown);
        return updatedAt;
    }

    private void createMenu() {
        android.content.Intent intent = new android.content.Intent(requireContext(),
                MenuEditorActivity.class);
        intent.putExtra(MenuEditorActivity.EXTRA_CREATE_NEW, true);
        startActivity(intent);
    }

    private void openEditor(String menuId) {
        android.content.Intent intent = new android.content.Intent(requireContext(),
                MenuEditorActivity.class);
        intent.putExtra(MenuEditorActivity.EXTRA_MENU_ID, menuId);
        startActivity(intent);
    }

}
