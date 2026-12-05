package com.bethanysbakery.admin.feature.menus;

import android.content.Intent;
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

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.feature.config.PublicConfig;
import com.bethanysbakery.admin.feature.menus.MenuEditorViewModel.EditorUiState;

/**
 * Baker overview (home/dashboard). Shows the published weekly menu card with bake days, Live badge,
 * and Edit menu / Share link actions, plus "+ Create next week's menu" when no menu exists.
 */
public class OverviewFragment extends Fragment {

    private MenusViewModel menusViewModel;
    private MenuEditorViewModel editorViewModel;

    private TextView weekLabel;
    private TextView weekTitle;
    private TextView bakeDays;
    private TextView liveBadgeContainer;
    private Button editMenuButton;
    private Button shareLinkButton;
    private Button createMenuButton;
    private TextView emptyState;

    private Menu currentMenu;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_overview, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel();
        menusViewModel = new ViewModelProvider(this).get(MenusViewModel.class);
        editorViewModel = new ViewModelProvider(this).get(MenuEditorViewModel.class);

        weekLabel = view.findViewById(R.id.weekLabel);
        weekTitle = view.findViewById(R.id.weekTitle);
        bakeDays = view.findViewById(R.id.bakeDays);
        liveBadgeContainer = view.findViewById(R.id.liveBadgeContainer);
        editMenuButton = view.findViewById(R.id.editMenuButton);
        shareLinkButton = view.findViewById(R.id.shareLinkButton);
        createMenuButton = view.findViewById(R.id.createMenuButton);
        emptyState = view.findViewById(R.id.emptyState);

        editMenuButton.setOnClickListener(v -> openEditor());
        shareLinkButton.setOnClickListener(v -> shareLink());
        createMenuButton.setOnClickListener(v -> createMenu());

        menusViewModel.getState().observe(getViewLifecycleOwner(), this::renderMenusList);
        editorViewModel.getState().observe(getViewLifecycleOwner(), this::render);

        menusViewModel.loadMenus();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh when the overview comes to the front so a just-published menu appears.
        if (menusViewModel != null) {
            menusViewModel.loadMenus();
        }
    }

    private void viewModel() {
        // no-op placeholder kept for symmetry
    }

    private void renderMenusList(MenusViewModel.UiState state) {
        if (state.menus == null || state.menus.isEmpty()) {
            return;
        }
        // Prefer the published menu; fall back to the most recently updated draft.
        Menu published = null;
        Menu mostRecent = null;
        for (MenuSummary summary : state.menus) {
            if (summary.status == MenuStatus.PUBLISHED) {
                published = summaryToMenu(summary);
                break;
            }
            if (mostRecent == null || summary.updatedAt != null
                    && (mostRecent.updatedAt == null
                            || summary.updatedAt.compareTo(mostRecent.updatedAt) > 0)) {
                mostRecent = summaryToMenu(summary);
            }
        }
        currentMenu = published != null ? published : mostRecent;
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
        java.time.LocalDate date = parseBakeDate(menu.dates == null || menu.dates.isEmpty()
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
            java.time.LocalDate d = parseBakeDate(date.bakeDate);
            sb.append(d == null ? date.bakeDate : MenuDateUtils.dayFullLabel(d));
        }
        return sb.toString();
    }

    private java.time.LocalDate parseBakeDate(String bakeDate) {
        if (bakeDate == null || bakeDate.isEmpty()) return null;
        try {
            return java.time.LocalDate.parse(bakeDate);
        } catch (Exception e) {
            return null;
        }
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
        // Fetched from server config; falls back to the build-time default.
        String url = getString(R.string.public_menu_url);
        if (url == null || url.isEmpty()) {
            url = "https://bakery.cherry-home.com/menu/";
        }
        return url;
    }

    private void createMenu() {
        Intent intent = new Intent(requireContext(), MenuEditorActivity.class);
        intent.putExtra(MenuEditorActivity.EXTRA_CREATE_NEW, true);
        startActivity(intent);
    }
}
