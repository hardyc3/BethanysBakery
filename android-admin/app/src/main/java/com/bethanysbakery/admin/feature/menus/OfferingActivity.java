package com.bethanysbakery.admin.feature.menus;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;
import com.bethanysbakery.admin.feature.catalog.CatalogViewModel;
import com.bethanysbakery.admin.feature.catalog.ItemTemplate;

@AndroidEntryPoint
public final class OfferingActivity extends ComponentActivity {
    private MenuEditorViewModel viewModel;
    private String menuId;
    private String menuDateId;
    private String offeringId;
    private Spinner templateId;
    private final List<ItemTemplate> itemTemplates = new ArrayList<>();
    private CatalogViewModel catalogViewModel;
    private EditText name;
    private EditText description;
    private EditText ingredients;
    private EditText allergens;
    private EditText priceCents;
    private EditText quantityLimit;
    private EditText maxPerCustomer;
    private final List<CheckBox> windowChecks = new ArrayList<>();
    private LinearLayout windowContainer;
    private TextView status;
    private String renderedMenuDateId;
    private boolean offeringPrefilled;
    private String selectedTemplateId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        menuId = getIntent().getStringExtra("menuId");
        menuDateId = getIntent().getStringExtra("menuDateId");
        offeringId = getIntent().getStringExtra("offeringId");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text(offeringId == null ? "New offering" : "Edit offering", 22, true));
        status = text("", 14, false);
        root.addView(status);

        TextView templateTitle = text("Item template", 14, false);
        root.addView(templateTitle);
        templateId = new Spinner(this);
        templateId.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new ArrayList<String>()));
        root.addView(templateId);
        name = field(root, "Name");
        description = field(root, "Description");
        ingredients = field(root, "Ingredients");
        allergens = field(root, "Allergen tags (comma-separated)");
        priceCents = field(root, "Price per item (cents)");
        quantityLimit = field(root, "Bake limit");
        maxPerCustomer = field(root, "Maximum per customer (optional)");
        priceCents.setInputType(InputType.TYPE_CLASS_NUMBER);
        quantityLimit.setInputType(InputType.TYPE_CLASS_NUMBER);
        maxPerCustomer.setInputType(InputType.TYPE_CLASS_NUMBER);

        TextView windowsTitle = text("Pickup windows", 16, true);
        root.addView(windowsTitle);
        windowContainer = new LinearLayout(this);
        windowContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(windowContainer);

        Button save = new Button(this);
        save.setText(offeringId == null ? "Create offering" : "Save offering");
        save.setOnClickListener(v -> saveOffering());
        root.addView(save);

        if (offeringId != null) {
            Button cancel = new Button(this);
            cancel.setText("Cancel offering");
            cancel.setOnClickListener(v -> confirmCancel());
            root.addView(cancel);
        }

        viewModel = new ViewModelProvider(this).get(MenuEditorViewModel.class);
        viewModel.getState().observe(this, this::render);
        viewModel.loadMenu(menuId);

        catalogViewModel = new ViewModelProvider(this).get(CatalogViewModel.class);
        catalogViewModel.getState().observe(this, catalogState -> {
            itemTemplates.clear();
            for (ItemTemplate template : catalogState.templates) {
                if (template.active) itemTemplates.add(template);
            }
            List<String> labels = new ArrayList<>();
            for (ItemTemplate template : itemTemplates) labels.add(template.name);
            templateId.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_dropdown_item, labels));
            preselectTemplate();
        });
        catalogViewModel.list(true);
    }

    private void render(MenuEditorViewModel.EditorUiState state) {
        if (state.error != null) status.setText(state.error.getDetail());
        if (state.saveError != null) status.setText(state.saveError.getDetail());
        if (state.saveMessage != null) status.setText(state.saveMessage);
        if (state.menu == null || state.selectedDate == null) return;
        if (!menuDateId.equals(state.selectedDate.id)) {
            viewModel.selectDate(menuDateId);
            return;
        }
        if (!menuDateId.equals(renderedMenuDateId)) {
            renderedMenuDateId = menuDateId;
            windowContainer.removeAllViews();
            windowChecks.clear();
            offeringPrefilled = false;
        }

        List<PickupWindow> windows = state.selectedDate.pickupWindows;
        if (windowContainer != null && windowContainer.getChildCount() == 0) {
            for (PickupWindow window : windows) {
                CheckBox check = new CheckBox(this);
                check.setText(window.label + " - " + window.maxOrders + " orders");
                check.setTag(window.id);
                windowContainer.addView(check);
                windowChecks.add(check);
            }
        }

        if (offeringId != null && !offeringPrefilled) {
            for (Offering offering : state.selectedDate.offerings) {
                if (offering.id.equals(offeringId)) {
                    selectedTemplateId = offering.itemTemplateId;
                    preselectTemplate();
                    name.setText(offering.name);
                    description.setText(offering.description);
                    ingredients.setText(offering.ingredientsText);
                    String allergensText = String.join(", ", offering.allergenTags);
                    allergens.setText(allergensText);
                    priceCents.setText(String.valueOf(offering.priceCents));
                    quantityLimit.setText(String.valueOf(offering.quantityLimit));
                    if (offering.maxPerCustomer != null) {
                        maxPerCustomer.setText(String.valueOf(offering.maxPerCustomer));
                    }
                    for (CheckBox check : windowChecks) {
                        check.setChecked(offering.windowIds.contains(check.getTag()));
                    }
                    offeringPrefilled = true;
                    break;
                }
            }
        }

    }

    private void preselectTemplate() {
        if (selectedTemplateId == null) return;
        for (int i = 0; i < itemTemplates.size(); i++) {
            if (selectedTemplateId.equals(itemTemplates.get(i).id)) {
                templateId.setSelection(i);
                return;
            }
        }
    }

    private void saveOffering() {
        try {
            List<String> windowIds = new ArrayList<>();
            for (CheckBox check : windowChecks) {
                if (check.isChecked()) windowIds.add((String) check.getTag());
            }
            List<String> allergenTags = new ArrayList<>();
            for (String tag : allergens.getText().toString().split(",")) {
                if (!tag.trim().isEmpty()) allergenTags.add(tag.trim());
            }
            Integer maxPerCustomerValue = maxPerCustomer.getText().toString().trim().isEmpty()
                    ? null : Integer.valueOf(maxPerCustomer.getText().toString().trim());
            int templatePosition = templateId.getSelectedItemPosition();
            if (templatePosition < 0 || templatePosition >= itemTemplates.size()) {
                Toast.makeText(this, "Select an active item template.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            OfferingWrite write = new OfferingWrite(
                    itemTemplates.get(templatePosition).id,
                    name.getText().toString().trim(),
                    description.getText().toString().trim(),
                    null,
                    ingredients.getText().toString().trim(),
                    allergenTags,
                    Integer.valueOf(priceCents.getText().toString().trim()),
                    Integer.valueOf(quantityLimit.getText().toString().trim()),
                    maxPerCustomerValue,
                    windowIds,
                    null);
            if (offeringId == null) {
                viewModel.createOffering(write);
            } else {
                confirmQuantityReductionThenUpdate(write);
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Price, bake limit, and customer limit must be numbers.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmQuantityReductionThenUpdate(OfferingWrite write) {
        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        if (state == null || state.selectedDate == null) {
            viewModel.updateOffering(offeringId, write);
            return;
        }
        for (Offering offering : state.selectedDate.offerings) {
            if (!offering.id.equals(offeringId)) continue;
            int reserved = offering.reservedCount == null ? 0 : offering.reservedCount;
            if (write.quantityLimit != null && write.quantityLimit < reserved) {
                new AlertDialog.Builder(this)
                        .setTitle("Reduce below reserved quantity?")
                        .setMessage(reserved + " items are reserved. The remaining quantity "
                                + "will be 0 until server availability changes.")
                        .setPositiveButton("Reduce",
                                (dialog, which) ->
                                        viewModel.updateOffering(offeringId, write))
                        .setNegativeButton("Keep current", null)
                        .show();
                return;
            }
        }
        viewModel.updateOffering(offeringId, write);
    }

    private void confirmCancel() {
        new AlertDialog.Builder(this)
                .setTitle("Cancel offering?")
                .setMessage("Cancel this offering with no active orders?")
                .setPositiveButton("Cancel offering",
                        (dialog, which) -> viewModel.cancelOffering(offeringId))
                .setNegativeButton("Keep offering", null)
                .show();
    }

    private EditText field(LinearLayout root, String hint) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        root.addView(edit);
        return edit;
    }

    private TextView text(String text, float size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }
}
