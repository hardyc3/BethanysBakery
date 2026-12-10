package com.bethanysbakery.admin.feature.menus;

import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.feature.catalog.ImageUploadValidator;
import com.bethanysbakery.admin.feature.catalog.CatalogViewModel;
import com.bethanysbakery.admin.feature.catalog.ItemTemplate;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;
import dagger.hilt.android.AndroidEntryPoint;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

@AndroidEntryPoint
public final class OfferingActivity extends ComponentActivity {
    private MenuEditorViewModel viewModel;
    private String menuId;
    private String menuDateId;
    private String offeringId;
    private Spinner templateId;
    private ImageView offeringPhoto;
    private Button choosePhotoButton;
    private final List<ItemTemplate> itemTemplates = new ArrayList<>();
    private CatalogViewModel catalogViewModel;
    private EditText name;
    private EditText description;
    private EditText ingredients;
    private EditText allergens;
    private EditText priceCents;
    private EditText quantityLimit;
    private EditText maxPerCustomer;
    private Button saveButton;
    private LinearLayout customizationContainer;
    private final List<CustomizationGroupForm> customizationForms = new ArrayList<>();
    private final List<CheckBox> windowChecks = new ArrayList<>();
    private LinearLayout windowContainer;
    private TextView status;
    private String renderedMenuDateId;
    private boolean offeringPrefilled;
    private String selectedTemplateId;
    private boolean bindingTemplates;
    private String photoMediaId;
    private boolean photoUploadPending;
    private File pendingPhotoFile;
    @Inject Executor background;
    @Inject AdminApi adminApi;
    private final ActivityResultLauncher<String> photoPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(),
                    this::handlePhotoSelection);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        menuId = getIntent().getStringExtra("menuId");
        menuDateId = getIntent().getStringExtra("menuDateId");
        offeringId = getIntent().getStringExtra("offeringId");

        setContentView(R.layout.activity_offering);
        TextView title = findViewById(R.id.offeringTitle);
        title.setText(offeringId == null ? "New offering" : "Edit offering");
        status = findViewById(R.id.offeringStatus);
        templateId = findViewById(R.id.templateId);
        offeringPhoto = findViewById(R.id.offeringPhoto);
        choosePhotoButton = findViewById(R.id.chooseOfferingPhoto);
        choosePhotoButton.setOnClickListener(v -> photoPicker.launch("image/*"));
        name = findViewById(R.id.offeringName);
        description = findViewById(R.id.offeringDescription);
        ingredients = findViewById(R.id.offeringIngredients);
        allergens = findViewById(R.id.offeringAllergens);
        priceCents = findViewById(R.id.offeringPriceCents);
        quantityLimit = findViewById(R.id.offeringQuantityLimit);
        maxPerCustomer = findViewById(R.id.offeringMaxPerCustomer);
        customizationContainer = findViewById(R.id.customizationContainer);
        windowContainer = findViewById(R.id.windowContainer);

        saveButton = findViewById(R.id.saveOffering);
        saveButton.setText(offeringId == null ? "Create offering" : "Save offering");
        saveButton.setEnabled(false);
        saveButton.setOnClickListener(v -> saveOffering());

        if (offeringId != null) {
            Button cancel = findViewById(R.id.cancelOffering);
            cancel.setVisibility(View.VISIBLE);
            cancel.setOnClickListener(v -> confirmCancel());
        }

        viewModel = new ViewModelProvider(this).get(MenuEditorViewModel.class);
        viewModel.getState().observe(this, this::render);
        viewModel.loadMenu(menuId);

        catalogViewModel = new ViewModelProvider(this).get(CatalogViewModel.class);
        catalogViewModel.getState().observe(this, catalogState -> {
            handlePhotoUploadState(catalogState);
            itemTemplates.clear();
            for (ItemTemplate template : catalogState.templates) {
                if (template.active) itemTemplates.add(template);
            }
            ensureCurrentTemplateOption();
            bindTemplates();
            if (offeringId == null && selectedTemplateId == null && !itemTemplates.isEmpty()) {
                selectTemplate(itemTemplates.get(0));
            }
        });
        templateId.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                       int position, long id) {
                if (!bindingTemplates && offeringId == null
                        && position >= 0 && position < itemTemplates.size()) {
                    selectTemplate(itemTemplates.get(position));
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        templateId.setEnabled(offeringId == null);
        catalogViewModel.list(true);
    }

    private void render(MenuEditorViewModel.EditorUiState state) {
        status.setText("");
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
        saveButton.setEnabled(!windows.isEmpty() && !state.saving && !photoUploadPending);

        if (offeringId != null && !offeringPrefilled) {
            for (Offering offering : state.selectedDate.offerings) {
                if (offering.id.equals(offeringId)) {
                    selectedTemplateId = offering.itemTemplateId;
                    photoMediaId = offering.photo == null ? null : offering.photo.id;
                    showPhoto(offering.photo);
                    ensureCurrentTemplateOption();
                    bindTemplates();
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
                    renderCustomizationGroups(OfferingCustomizationMapper.fromOffering(
                            offering.customizationGroups));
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

    private void ensureCurrentTemplateOption() {
        if (offeringId == null || selectedTemplateId == null) return;
        for (ItemTemplate template : itemTemplates) {
            if (selectedTemplateId.equals(template.id)) return;
        }
        itemTemplates.add(new ItemTemplate(selectedTemplateId, "Current template (inactive)",
                null, null, null, null, false, null, 0, null, null));
    }

    private void bindTemplates() {
        List<String> labels = new ArrayList<>();
        for (ItemTemplate template : itemTemplates) labels.add(template.name);
        bindingTemplates = true;
        templateId.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, labels));
        preselectTemplate();
        templateId.post(() -> bindingTemplates = false);
    }

    private void selectTemplate(ItemTemplate template) {
        if (template.id.equals(selectedTemplateId)) return;
        selectedTemplateId = template.id;
        bindTemplateFields(template, name, description, ingredients, allergens);
        photoMediaId = template.photo == null ? null : template.photo.id;
        showPhoto(template.photo);
        renderCustomizationGroups(OfferingCustomizationMapper.fromTemplate(
                template.customizationGroups));
    }

    static void bindTemplateFields(ItemTemplate template, EditText name, EditText description,
                                   EditText ingredients, EditText allergens) {
        name.setText(template.name);
        description.setText(template.description);
        ingredients.setText(template.ingredientsText);
        allergens.setText(String.join(", ", template.allergenTags));
    }

    private void renderCustomizationGroups(List<OfferingOptionGroupWrite> groups) {
        customizationContainer.removeAllViews();
        customizationForms.clear();
        for (OfferingOptionGroupWrite group : groups) {
            View groupView = LayoutInflater.from(this)
                    .inflate(R.layout.item_offering_customization_group,
                            customizationContainer, false);
            CustomizationGroupForm form = new CustomizationGroupForm(
                    group.id, group.sortOrder,
                    groupView.findViewById(R.id.customizationGroupEnabled),
                    groupView.findViewById(R.id.customizationGroupName),
                    groupView.findViewById(R.id.customizationSelectionType),
                    groupView.findViewById(R.id.customizationRequired),
                    groupView.findViewById(R.id.customizationMinSelections),
                    groupView.findViewById(R.id.customizationMaxSelections),
                    groupView.findViewById(R.id.customizationOptions));
            form.included.setChecked(true);
            form.name.setText(group.name);
            form.required.setChecked(Boolean.TRUE.equals(group.required));
            form.minSelections.setText(String.valueOf(group.minSelections));
            form.maxSelections.setText(String.valueOf(group.maxSelections));
            ArrayAdapter<String> selectionTypes = new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, Arrays.asList("SINGLE", "MULTI"));
            selectionTypes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            form.selectionType.setAdapter(selectionTypes);
            form.selectionType.setSelection("MULTI".equals(group.selectionType) ? 1 : 0);

            for (OfferingOptionWrite option : group.options) {
                View optionView = LayoutInflater.from(this)
                        .inflate(R.layout.item_offering_customization_option,
                                form.optionsContainer, false);
                CustomizationOptionForm optionForm = new CustomizationOptionForm(
                        option.id,
                        option.sortOrder == null ? form.options.size() : option.sortOrder,
                        optionView.findViewById(R.id.customizationOptionName),
                        optionView.findViewById(R.id.customizationPriceDelta),
                        optionView.findViewById(R.id.customizationOptionAvailable));
                optionForm.name.setText(option.name);
                optionForm.priceDelta.setText(String.valueOf(option.priceDeltaCents));
                optionForm.available.setChecked(!Boolean.FALSE.equals(option.available));
                form.options.add(optionForm);
                form.optionsContainer.addView(optionView);
            }
            customizationForms.add(form);
            customizationContainer.addView(groupView);
        }
    }

    private List<OfferingOptionGroupWrite> readCustomizationGroups() {
        List<OfferingOptionGroupWrite> groups = new ArrayList<>();
        for (CustomizationGroupForm form : customizationForms) {
            if (!form.included.isChecked()) continue;
            List<OfferingOptionWrite> options = new ArrayList<>();
            for (CustomizationOptionForm option : form.options) {
                options.add(new OfferingOptionWrite(option.id,
                        option.name.getText().toString().trim(),
                        Integer.valueOf(option.priceDelta.getText().toString().trim()),
                        option.available.isChecked(), option.sortOrder));
            }
            groups.add(new OfferingOptionGroupWrite(form.id,
                    form.name.getText().toString().trim(),
                    String.valueOf(form.selectionType.getSelectedItem()),
                    form.required.isChecked(),
                    Integer.valueOf(form.minSelections.getText().toString().trim()),
                    Integer.valueOf(form.maxSelections.getText().toString().trim()),
                    form.sortOrder, options));
        }
        return groups;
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
            String templateForWrite = selectedTemplateId;
            if (offeringId == null) {
                int templatePosition = templateId.getSelectedItemPosition();
                if (templatePosition >= 0 && templatePosition < itemTemplates.size()) {
                    templateForWrite = itemTemplates.get(templatePosition).id;
                }
            }
            if (templateForWrite == null) {
                Toast.makeText(this, "Select an active item template.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            OfferingWrite write = new OfferingWrite(
                    templateForWrite,
                    name.getText().toString().trim(),
                    description.getText().toString().trim(),
                    photoMediaId,
                    ingredients.getText().toString().trim(),
                    allergenTags,
                    Integer.valueOf(priceCents.getText().toString().trim()),
                    Integer.valueOf(quantityLimit.getText().toString().trim()),
                    maxPerCustomerValue,
                    windowIds,
                    readCustomizationGroups());
            if (offeringId == null) {
                viewModel.createOffering(write);
            } else {
                confirmQuantityReductionThenUpdate(write);
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Price, quantities, and customization values must be numbers.",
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
                                + "will remain 0 while reservations exceed the new bake limit.")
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

    private void handlePhotoSelection(Uri uri) {
        if (uri == null) return;
        String mimeType = getContentResolver().getType(uri);
        if (!ImageUploadValidator.isSupportedMimeType(mimeType)) {
            Toast.makeText(this, "Choose a JPEG, PNG, or WebP image.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        photoUploadPending = true;
        choosePhotoButton.setEnabled(false);
        saveButton.setEnabled(false);
        status.setText("Preparing photo…");
        background.execute(() -> {
            File photoFile = new File(getCacheDir(),
                    "offering-photo-" + System.nanoTime());
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(photoFile)) {
                if (input == null) throw new IOException("Could not read selected photo");
                byte[] buffer = new byte[8192];
                long totalBytes = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    totalBytes += count;
                    if (totalBytes > ImageUploadValidator.MAX_SIZE_BYTES) {
                        throw new IllegalArgumentException("Photo must be 10 MB or smaller.");
                    }
                    output.write(buffer, 0, count);
                }
                if (!ImageUploadValidator.isAcceptableSize(totalBytes)) {
                    throw new IllegalArgumentException("Photo must not be empty.");
                }
                runOnUiThread(() -> startPhotoUpload(photoFile, mimeType));
            } catch (IOException | IllegalArgumentException | SecurityException e) {
                photoFile.delete();
                runOnUiThread(() -> {
                    photoUploadPending = false;
                    choosePhotoButton.setEnabled(true);
                    status.setText(e.getMessage());
                    updateSaveButton();
                });
            }
        });
    }

    private void startPhotoUpload(File photoFile, String mimeType) {
        if (isFinishing() || isDestroyed()) {
            photoFile.delete();
            photoUploadPending = false;
            return;
        }
        pendingPhotoFile = photoFile;
        RequestBody body = RequestBody.create(photoFile, MediaType.parse(mimeType));
        MultipartBody.Part part = MultipartBody.Part.createFormData(
                "file", photoFile.getName(), body);
        catalogViewModel.upload(part);
    }

    private void handlePhotoUploadState(CatalogViewModel.UiState state) {
        if (state.uploading) {
            status.setText("Uploading photo…");
            return;
        }
        if (!photoUploadPending) return;

        photoUploadPending = false;
        if (pendingPhotoFile != null) {
            pendingPhotoFile.delete();
            pendingPhotoFile = null;
        }
        choosePhotoButton.setEnabled(true);
        if (state.uploadError != null) {
            status.setText(state.uploadError.getDetail());
        } else if (state.uploadedMedia != null) {
            photoMediaId = state.uploadedMedia.id;
            showPhoto(state.uploadedMedia);
            status.setText("Photo uploaded");
        } else {
            status.setText("Photo upload returned no image.");
        }
        updateSaveButton();
    }

    private void showPhoto(Media media) {
        offeringPhoto.setContentDescription(
                media == null ? "No offering photo" : "Offering photo");
        offeringPhoto.setVisibility(media == null || media.url == null
                || media.url.trim().isEmpty() ? View.GONE : View.VISIBLE);
        RemoteImageLoader.load(offeringPhoto, media, adminApi, background);
    }

    private void updateSaveButton() {
        MenuEditorViewModel.EditorUiState state = viewModel.getLastState();
        saveButton.setEnabled(!windowChecks.isEmpty() && state != null
                && !state.saving && !photoUploadPending);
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

    private static final class CustomizationGroupForm {
        final String id;
        final int sortOrder;
        final CheckBox included;
        final EditText name;
        final Spinner selectionType;
        final CheckBox required;
        final EditText minSelections;
        final EditText maxSelections;
        final LinearLayout optionsContainer;
        final List<CustomizationOptionForm> options = new ArrayList<>();

        CustomizationGroupForm(String id, Integer sortOrder, CheckBox included, EditText name,
                               Spinner selectionType, CheckBox required, EditText minSelections,
                               EditText maxSelections, LinearLayout optionsContainer) {
            this.id = id;
            this.sortOrder = sortOrder == null ? 0 : sortOrder;
            this.included = included;
            this.name = name;
            this.selectionType = selectionType;
            this.required = required;
            this.minSelections = minSelections;
            this.maxSelections = maxSelections;
            this.optionsContainer = optionsContainer;
        }
    }

    private static final class CustomizationOptionForm {
        final String id;
        final int sortOrder;
        final EditText name;
        final EditText priceDelta;
        final CheckBox available;

        CustomizationOptionForm(String id, Integer sortOrder, EditText name, EditText priceDelta,
                                CheckBox available) {
            this.id = id;
            this.sortOrder = sortOrder == null ? 0 : sortOrder;
            this.name = name;
            this.priceDelta = priceDelta;
            this.available = available;
        }
    }
}
