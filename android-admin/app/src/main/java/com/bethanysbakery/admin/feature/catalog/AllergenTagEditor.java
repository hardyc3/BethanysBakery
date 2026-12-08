package com.bethanysbakery.admin.feature.catalog;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AllergenTagEditor extends LinearLayout {
    private static final int MAX_TAGS = 20;
    private static final int MAX_TAG_LENGTH = 60;

    private final Map<String, String> tags = new LinkedHashMap<>();
    private final Runnable onChange;
    private final LinearLayout chips;
    private final LinearLayout suggestions;
    private final EditText input;
    private final TextView error;

    public AllergenTagEditor(Context context, Runnable onChange) {
        super(context);
        this.onChange = onChange;
        setOrientation(VERTICAL);

        TextView label = new TextView(context);
        label.setText("Allergens");
        label.setTypeface(null, Typeface.BOLD);
        addView(label, matchWrap());

        chips = new LinearLayout(context);
        chips.setOrientation(VERTICAL);
        addView(chips, matchWrap());

        LinearLayout entry = new LinearLayout(context);
        entry.setOrientation(HORIZONTAL);
        input = new EditText(context);
        input.setHint("Add custom allergen");
        input.setSingleLine(true);
        input.setTag("allergen-input");
        entry.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        Button add = new Button(context);
        add.setText("Add");
        add.setTag("add-allergen");
        add.setOnClickListener(view -> {
            if (addAllergenTag(input.getText().toString())) input.setText("");
        });
        entry.addView(add, wrapWrap());
        addView(entry, matchWrap());

        TextView suggestionLabel = new TextView(context);
        suggestionLabel.setText("Suggestions");
        addView(suggestionLabel, matchWrap());

        suggestions = new LinearLayout(context);
        suggestions.setOrientation(VERTICAL);
        addView(suggestions, matchWrap());

        error = new TextView(context);
        error.setTextColor(Color.RED);
        error.setVisibility(GONE);
        addView(error, matchWrap());

        renderSuggestions();
    }

    public List<String> getAllergenTags() {
        return new ArrayList<>(tags.values());
    }

    public void setAllergenTags(List<String> values) {
        tags.clear();
        if (values != null) {
            for (String value : values) {
                if (value == null) continue;
                String tag = value.trim();
                if (tag.isEmpty() || tag.length() > MAX_TAG_LENGTH || tags.size() == MAX_TAGS) continue;
                tags.put(key(tag), tag);
            }
        }
        clearError();
        renderTags();
        renderSuggestions();
    }

    public boolean addAllergenTag(String value) {
        String tag = value == null ? "" : value.trim();
        if (tag.isEmpty()) {
            showError("Enter an allergen tag.");
            return false;
        }
        if (tag.length() > MAX_TAG_LENGTH) {
            showError("Allergen tags must be at most 60 characters.");
            return false;
        }
        String key = key(tag);
        if (tags.containsKey(key)) {
            showError("Allergen already added.");
            return false;
        }
        if (tags.size() >= MAX_TAGS) {
            showError("At most 20 allergen tags are allowed.");
            return false;
        }
        tags.put(key, tag);
        clearError();
        renderTags();
        renderSuggestions();
        onChange.run();
        return true;
    }

    public String getErrorMessage() {
        return error.getText().toString();
    }

    private void removeAllergenTag(String value) {
        tags.remove(key(value));
        clearError();
        renderTags();
        renderSuggestions();
        onChange.run();
    }

    private void renderTags() {
        chips.removeAllViews();
        for (String tag : tags.values()) {
            TextView chip = new TextView(getContext());
            chip.setText(tag + "  ×");
            chip.setContentDescription("Remove allergen " + tag);
            chip.setTag("remove-allergen-" + tag);
            chip.setFocusable(true);
            chip.setClickable(true);
            chip.setPadding(24, 12, 24, 12);
            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.rgb(245, 239, 230));
            background.setCornerRadius(48);
            chip.setBackground(background);
            chip.setOnClickListener(view -> removeAllergenTag(tag));
            chips.addView(chip, wrapWrap());
        }
    }

    private void renderSuggestions() {
        suggestions.removeAllViews();
        for (String suggestion : AllergenSuggestions.values()) {
            Button button = new Button(getContext());
            button.setText(suggestion);
            button.setTag("suggestion-" + key(suggestion));
            button.setContentDescription("Add suggested allergen " + suggestion);
            button.setEnabled(!tags.containsKey(key(suggestion)));
            button.setOnClickListener(view -> addAllergenTag(suggestion));
            suggestions.addView(button, wrapWrap());
        }
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(VISIBLE);
    }

    private void clearError() {
        error.setText("");
        error.setVisibility(GONE);
    }

    private static String key(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static LayoutParams matchWrap() {
        return new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LayoutParams wrapWrap() {
        return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
