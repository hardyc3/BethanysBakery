package com.bethanysbakery.admin.feature.catalog;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.UiThread;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.feature.catalog.CatalogViewModel.UiState;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dagger.hilt.android.AndroidEntryPoint;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

@AndroidEntryPoint
public final class CatalogActivity extends ComponentActivity {
    private CatalogViewModel viewModel;
    private ScrollView scroll;
    private LinearLayout root;
    private EditText search;
    private LinearLayout templateList;
    private LinearLayout editor;
    private TextView status;
    private String activeFilter = "ALL";
    private EditText name;
    private EditText description;
    private EditText ingredients;
    private AllergenTagEditor allergenTags;
    private CheckBox active;
    private LinearLayout groups;
    private ImageView photo;
    private Button retryUpload;
    private Button saveButton;

    private String editingId;
    private boolean showEditor;
    private boolean photoRemoved;

    private final ActivityResultLauncher<String> gallery =
            registerForActivityResult(new ActivityResultContracts.GetContent(),
                    this::pickGalleryResult);
    private final ActivityResultLauncher<Void> camera =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(),
                    this::pickCameraResult);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        viewModel = new ViewModelProvider(this).get(CatalogViewModel.class);
        viewModel.getState().observe(this, this::render);
        viewModel.list(null);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                UiState state = viewModel.getLastState();
                if (showEditor && state != null && state.unsaved) {
                    new AlertDialog.Builder(CatalogActivity.this)
                            .setTitle("Discard changes?")
                            .setMessage("Unsaved item template changes will be lost.")
                            .setPositiveButton("Discard", (dialog, which) -> closeEditor())
                            .setNegativeButton("Keep editing", null)
                            .show();
                } else {
                    closeEditor();
                }
            }
        });
    }

    private void buildUi() {
        scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);
        scroll.addView(root);
        setContentView(scroll);

        TextView title = text("Item templates", 22, true);
        root.addView(title);

        status = text("", 14, false);
        root.addView(status);

        search = edit("Search by name");
        root.addView(search);
        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        for (String filter : new String[]{"ALL", "ACTIVE", "INACTIVE"}) {
            Button filterButton = new Button(this);
            filterButton.setText(filter.substring(0, 1) + filter.substring(1).toLowerCase(Locale.ROOT));
            filterButton.setOnClickListener(v -> {
                activeFilter = filter;
                filterList(search.getText().toString());
            });
            filters.addView(filterButton);
        }
        root.addView(filters);

        Button newItem = new Button(this);
        newItem.setText("New item");
        newItem.setOnClickListener(v -> openNewEditor());
        root.addView(newItem);

        templateList = new LinearLayout(this);
        templateList.setOrientation(LinearLayout.VERTICAL);
        root.addView(templateList);

        editor = new LinearLayout(this);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.setVisibility(View.GONE);
        root.addView(editor);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterList(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void openNewEditor() {
        showEditor = true;
        editingId = null;
        photoRemoved = false;
        templateList.setVisibility(View.GONE);
        search.setVisibility(View.GONE);
        editor.setVisibility(View.VISIBLE);
        viewModel.clearEditor();
        buildEditor(null);
    }

    private void closeEditor() {
        showEditor = false;
        editingId = null;
        photoRemoved = false;
        editor.setVisibility(View.GONE);
        templateList.setVisibility(View.VISIBLE);
        search.setVisibility(View.VISIBLE);
        viewModel.clearEditor();
        viewModel.list(null);
    }

    private void buildEditor(ItemTemplate template) {
        editor.removeAllViews();
        editor.addView(text(template == null ? "New item template" : "Edit item template", 20, true));

        buildPhotoControls(template);
        buildItemFields(template);
        buildCustomizationGroups(template);
        addEditorActions(template);
        watchItemFields();
    }

    private void buildPhotoControls(ItemTemplate template) {
        photo = new ImageView(this);
        photo.setAdjustViewBounds(true);
        photo.setMaxHeight(600);
        photo.setContentDescription("Item template photo");
        editor.addView(photo);
        if (template != null && template.photo != null) {
            photo.setTag(template.photo.url);
            loadRemotePhoto(photo, template.photo.url);
        }

        Button choose = new Button(this);
        choose.setText("Choose photo");
        choose.setOnClickListener(v -> gallery.launch("image/*"));
        editor.addView(choose);
        Button cameraButton = new Button(this);
        cameraButton.setText("Take photo");
        cameraButton.setOnClickListener(v -> camera.launch(null));
        editor.addView(cameraButton);

        Button removePhoto = new Button(this);
        removePhoto.setText("Remove photo");
        removePhoto.setOnClickListener(v -> {
            photoRemoved = true;
            photo.setTag(null);
            photo.setImageDrawable(null);
            viewModel.clearPhoto();
        });
        editor.addView(removePhoto);

        retryUpload = new Button(this);
        retryUpload.setText("Retry photo upload");
        retryUpload.setVisibility(View.GONE);
        retryUpload.setOnClickListener(v -> {
            Object pending = photo.getTag();
            if (pending instanceof String) pending = null;
            if (pending instanceof PendingPhoto) upload((PendingPhoto) pending);
        });
        editor.addView(retryUpload);
    }

    private void buildItemFields(ItemTemplate template) {
        name = edit("Name");
        description = edit("Description");
        ingredients = edit("Ingredients");
        allergenTags = new AllergenTagEditor(this, () -> viewModel.markUnsaved(true));
        active = new CheckBox(this);
        active.setText("Active");
        active.setChecked(template == null || template.active);

        if (template != null) {
            name.setText(template.name);
            description.setText(template.description);
            ingredients.setText(template.ingredientsText);
            allergenTags.setAllergenTags(template.allergenTags);
            active.setChecked(template.active);
        }
        active.setOnCheckedChangeListener((button, checked) -> viewModel.markUnsaved(true));

        editor.addView(name);
        editor.addView(description);
        editor.addView(ingredients);
        editor.addView(allergenTags);
        editor.addView(active);
    }

    private void buildCustomizationGroups(ItemTemplate template) {
        TextView groupsTitle = text("Customization groups", 16, true);
        editor.addView(groupsTitle);
        groups = new LinearLayout(this);
        groups.setOrientation(LinearLayout.VERTICAL);
        editor.addView(groups);

        if (template == null || template.customizationGroups.isEmpty()) {
            addGroup(null);
        } else {
            for (CustomizationGroup group : template.customizationGroups) addGroup(group);
        }

        Button addGroup = new Button(this);
        addGroup.setText("Add customization group");
        addGroup.setOnClickListener(v -> {
            addGroup(null);
            viewModel.markUnsaved(true);
        });
        editor.addView(addGroup);
    }

    private void addEditorActions(ItemTemplate template) {
        Button save = new Button(this);
        save.setText(template == null ? "Save item" : "Replace item");
        save.setOnClickListener(v -> saveTemplate());
        editor.addView(save);
        saveButton = save;

        if (template != null) {
            Button deactivate = new Button(this);
            deactivate.setText("Deactivate");
            deactivate.setOnClickListener(v -> confirmDeactivate(template.id));
            editor.addView(deactivate);
        }
    }

    private void watchItemFields() {
        TextWatcher unsaved = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.markUnsaved(true);
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        name.addTextChangedListener(unsaved);
        description.addTextChangedListener(unsaved);
        ingredients.addTextChangedListener(unsaved);
    }

    private void addGroup(CustomizationGroup source) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16, 16, 16, 16);
        card.setTag(new ArrayList<LinearLayout>());

        EditText groupName = edit("Group name");
        CheckBox required = new CheckBox(this);
        required.setText("Required");
        EditText selection = edit("Selection type: SINGLE or MULTI");
        EditText min = edit("Minimum selections");
        EditText max = edit("Maximum selections");

        if (source != null) {
            groupName.setText(source.name);
            required.setChecked(source.required);
            selection.setText(source.selectionType);
            min.setText(String.valueOf(source.minSelections));
            max.setText(String.valueOf(source.maxSelections));
        } else {
            selection.setText("SINGLE");
            min.setText("0");
            max.setText("1");
        }

        card.addView(groupName);
        card.addView(required);
        card.addView(selection);
        card.addView(min);
        card.addView(max);
        markUnsavedOnChange(groupName);
        markUnsavedOnChange(selection);
        markUnsavedOnChange(min);
        markUnsavedOnChange(max);
        required.setOnCheckedChangeListener((button, checked) -> viewModel.markUnsaved(true));

        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        card.addView(options);
        if (source == null || source.options.isEmpty()) {
            addOption(options, null);
        } else {
            for (CustomizationOption option : source.options) addOption(options, option);
        }

        Button addOption = new Button(this);
        addOption.setText("Add option");
        addOption.setOnClickListener(v -> {
            addOption(options, null);
            viewModel.markUnsaved(true);
        });
        card.addView(addOption);

        Button remove = new Button(this);
        remove.setText("Remove group");
        remove.setOnClickListener(v -> {
            groups.removeView(card);
            viewModel.markUnsaved(true);
        });
        card.addView(remove);
        Button moveUp = new Button(this);
        moveUp.setText("Move group up");
        moveUp.setOnClickListener(v -> moveChild(groups, card, -1));
        card.addView(moveUp);
        Button moveDown = new Button(this);
        moveDown.setText("Move group down");
        moveDown.setOnClickListener(v -> moveChild(groups, card, 1));
        card.addView(moveDown);

        groups.addView(card);
    }

    private void addOption(LinearLayout container, CustomizationOption source) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        EditText optionName = edit("Option name");
        EditText delta = edit("Price delta cents");
        CheckBox available = new CheckBox(this);
        available.setText("Available");
        if (source == null) {
            delta.setText("0");
            available.setChecked(true);
        } else {
            optionName.setText(source.name);
            delta.setText(String.valueOf(source.priceDeltaCents));
            available.setChecked(source.available);
        }
        markUnsavedOnChange(optionName);
        markUnsavedOnChange(delta);
        available.setOnCheckedChangeListener((button, checked) -> viewModel.markUnsaved(true));
        row.addView(optionName);
        row.addView(delta);
        row.addView(available);
        Button remove = new Button(this);
        remove.setText("Remove option");
        remove.setOnClickListener(v -> {
            container.removeView(row);
            viewModel.markUnsaved(true);
        });
        row.addView(remove);
        Button moveUp = new Button(this);
        moveUp.setText("Move option up");
        moveUp.setOnClickListener(v -> moveChild(container, row, -1));
        row.addView(moveUp);
        Button moveDown = new Button(this);
        moveDown.setText("Move option down");
        moveDown.setOnClickListener(v -> moveChild(container, row, 1));
        row.addView(moveDown);
        container.addView(row);
    }

    private void moveChild(LinearLayout container, View child, int delta) {
        int index = container.indexOfChild(child);
        int target = index + delta;
        if (index < 0 || target < 0 || target >= container.getChildCount()) return;
        container.removeView(child);
        container.addView(child, target);
        viewModel.markUnsaved(true);
    }

    private void saveTemplate() {
        UiState state = viewModel.getLastState();
        if (state != null && (state.saving || state.uploading)) {
            Toast.makeText(this, "Wait for photo upload or save to finish.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        ItemTemplate existing = state == null ? null : state.editorTemplate;
        String id = editingId != null ? editingId : existing == null ? null : existing.id;

        String photoId = null;
        UiState latest = viewModel.getLastState();
        if (!photoRemoved && latest != null && latest.uploadedMedia != null) {
            photoId = latest.uploadedMedia.id;
        } else if (!photoRemoved && existing != null && existing.photo != null) {
            photoId = existing.photo.id;
        }

        List<CustomizationGroupWrite> writes = collectGroups();
        Set<String> normalizedAllergens =
                ItemTemplateValidator.normalizeAllergens(allergenTags.getAllergenTags());
        ItemTemplateWrite write = new ItemTemplateWrite(
                name.getText().toString().trim(),
                description.getText().toString(),
                photoId,
                ingredients.getText().toString(),
                new ArrayList<>(normalizedAllergens),
                active.isChecked(),
                writes);
        viewModel.save(id, write);
    }

    private List<CustomizationGroupWrite> collectGroups() {
        List<CustomizationGroupWrite> result = new ArrayList<>();
        for (int i = 0; i < groups.getChildCount(); i++) {
            LinearLayout groupCard = (LinearLayout) groups.getChildAt(i);
            result.add(collectGroup(groupCard, i));
        }
        return result;
    }

    private CustomizationGroupWrite collectGroup(LinearLayout groupCard, int position) {
        EditText groupName = (EditText) groupCard.getChildAt(0);
        CheckBox required = (CheckBox) groupCard.getChildAt(1);
        EditText selection = (EditText) groupCard.getChildAt(2);
        EditText min = (EditText) groupCard.getChildAt(3);
        EditText max = (EditText) groupCard.getChildAt(4);
        LinearLayout optionsContainer = (LinearLayout) groupCard.getChildAt(5);
        List<CustomizationOptionWrite> options = collectOptions(optionsContainer);
        return new CustomizationGroupWrite(
                null, groupName.getText().toString().trim(),
                selection.getText().toString().trim().toUpperCase(Locale.ROOT),
                required.isChecked(), parseInt(min.getText().toString()),
                parseInt(max.getText().toString()), position, options);
    }

    private List<CustomizationOptionWrite> collectOptions(LinearLayout optionsContainer) {
        List<CustomizationOptionWrite> options = new ArrayList<>();
        for (int i = 0; i < optionsContainer.getChildCount(); i++) {
            LinearLayout optionRow = (LinearLayout) optionsContainer.getChildAt(i);
            EditText optionName = (EditText) optionRow.getChildAt(0);
            EditText delta = (EditText) optionRow.getChildAt(1);
            CheckBox available = (CheckBox) optionRow.getChildAt(2);
            int cents = parseInt(delta.getText().toString());
            options.add(new CustomizationOptionWrite(null, optionName.getText().toString().trim(),
                    cents, available.isChecked(), i));
        }
        return options;
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ignored) {
            return Integer.MIN_VALUE;
        }
    }

    private void markUnsavedOnChange(EditText field) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.markUnsaved(true);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void confirmDeactivate(String id) {
        new AlertDialog.Builder(this)
                .setTitle("Deactivate item?")
                .setMessage("Existing offerings keep their snapshot. This template cannot be selected for new offerings.")
                .setPositiveButton("Deactivate", (dialog, which) -> viewModel.deactivate(id))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void render(UiState state) {
        renderStatus(state);
        if (saveButton != null) saveButton.setEnabled(!state.saving && !state.uploading);

        if (!showEditor) renderList(state.templates);
        if (showEditor && state.editorTemplate != null && name == null) {
            editingId = state.editorTemplate.id;
            buildEditor(state.editorTemplate);
        }
        if (retryUpload != null) retryUpload.setVisibility(state.uploadError == null ? View.GONE : View.VISIBLE);
        if (state.uploadedMedia != null && photo != null) {
            photo.setTag(state.uploadedMedia.url);
            loadRemotePhoto(photo, state.uploadedMedia.url);
        }
    }

    private void renderStatus(UiState state) {
        if (state.error != null) status.setText(state.error.getTitle());
        else if (state.saveError != null) {
            StringBuilder message = new StringBuilder(state.saveError.getTitle());
            if (state.saveError.getDetail() != null) {
                message.append(": ").append(state.saveError.getDetail());
            }
            for (com.bethanysbakery.admin.core.network.FieldError fieldError
                    : state.saveError.getFieldErrors()) {
                message.append("\n").append(fieldError.field).append(": ")
                        .append(fieldError.message);
            }
            status.setText(message.toString());
        }
        else if (state.uploadError != null) status.setText("Upload failed: " + state.uploadError.getTitle());
        else status.setText(state.saveMessage == null ? "" : state.saveMessage);
    }

    private void renderList(List<ItemTemplate> templates) {
        templateList.removeAllViews();
        filterList(search.getText().toString(), templates);
    }

    private void filterList(String query) {
        UiState state = viewModel.getLastState();
        if (state != null) filterList(query, state.templates);
    }

    private void filterList(String query, List<ItemTemplate> templates) {
        templateList.removeAllViews();
        String needle = query.toLowerCase(Locale.ROOT);
        for (ItemTemplate template : templates) {
            if (matchesFilter(template, needle)) templateList.addView(createTemplateCard(template));
        }
    }

    private boolean matchesFilter(ItemTemplate template, String needle) {
        if (!template.name.toLowerCase(Locale.ROOT).contains(needle)) return false;
        if ("ACTIVE".equals(activeFilter) && !template.active) return false;
        return !"INACTIVE".equals(activeFilter) || !template.active;
    }

    private LinearLayout createTemplateCard(ItemTemplate template) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16, 16, 16, 16);
        if (template.photo != null) {
            ImageView thumb = new ImageView(this);
            thumb.setAdjustViewBounds(true);
            thumb.setMaxHeight(300);
            thumb.setContentDescription(template.name + " photo");
            loadRemotePhoto(thumb, template.photo.url);
            card.addView(thumb);
        }
        card.addView(text(template.name, 16, true));
        card.addView(text((template.active ? "Active" : "Inactive")
                + " · " + template.allergenTags.size() + " allergens"
                + " · " + template.customizationGroups.size() + " groups", 13, false));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> openTemplate(template.id));
        return card;
    }

    private void openTemplate(String id) {
        showEditor = true;
        editingId = id;
        photoRemoved = false;
        templateList.setVisibility(View.GONE);
        search.setVisibility(View.GONE);
        editor.setVisibility(View.VISIBLE);
        name = null;
        viewModel.open(id);
    }

    @UiThread
    private void pickGalleryResult(Uri uri) {
        if (uri == null) return;
        String mime = getContentResolver().getType(uri);
        if (!ImageUploadValidator.isSupportedMimeType(mime)) {
            Toast.makeText(this, "Choose a JPEG, PNG, or WebP image.", Toast.LENGTH_LONG).show();
            return;
        }
        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
            try (InputStream boundsInput = getContentResolver().openInputStream(uri)) {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(boundsInput, null, bounds);
                int inSampleSize = 1;
                while (bounds.outWidth / inSampleSize > 3200
                        || bounds.outHeight / inSampleSize > 3200) {
                    inSampleSize *= 2;
                }
                BitmapFactory.Options decode = new BitmapFactory.Options();
                decode.inSampleSize = inSampleSize;
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    Bitmap bitmap = BitmapFactory.decodeStream(input, null, decode);
                    if (bitmap == null) throw new IllegalArgumentException("Unsupported or damaged image");
                    PendingPhoto pending = compress(bitmap);
                    runOnUiThread(() -> upload(pending));
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Could not read photo: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    @UiThread
    private void pickCameraResult(Bitmap bitmap) {
        if (bitmap == null) return;
        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
            try {
                PendingPhoto pending = compress(bitmap);
                runOnUiThread(() -> upload(pending));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Could not process photo: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    @WorkerThread
    private PendingPhoto compress(Bitmap source) throws Exception {
        if (source == null) throw new IllegalArgumentException("No image");
        int width = source.getWidth();
        int height = source.getHeight();
        float scale = Math.min(1f, 1600f / Math.max(width, height));
        Bitmap scaled = scale == 1f ? source : Bitmap.createScaledBitmap(
                source, Math.max(1, Math.round(width * scale)),
                Math.max(1, Math.round(height * scale)), true);

        int quality = 90;
        byte[] bytes;
        do {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output);
            bytes = output.toByteArray();
            quality -= 10;
        } while (bytes.length > ImageUploadValidator.MAX_SIZE_BYTES && quality >= 30);

        if (!ImageUploadValidator.isAcceptableSize(bytes.length)) {
            throw new IllegalArgumentException("Photo remains over 10 MB");
        }
        File file = new File(getCacheDir(), "item-template-" + System.nanoTime() + ".jpg");
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(bytes);
        }
        return new PendingPhoto(file);
    }

    @UiThread
    private void upload(PendingPhoto pending) {
        photoRemoved = false;
        photo.setTag(pending);
        RequestBody body = RequestBody.create(pending.file,
                MediaType.parse("image/jpeg"));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file",
                pending.file.getName(), body);
        viewModel.upload(part);
    }

    private void loadRemotePhoto(ImageView target, String url) {
        if (url == null || url.trim().isEmpty()) return;
        target.setTag(url);
        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
            try {
                Request request = new Request.Builder().url(url).get().build();
                try (Response response = new OkHttpClient().newCall(request).execute()) {
                    if (!response.isSuccessful() || response.body() == null) return;
                    byte[] bytes = response.body().bytes();
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    runOnUiThread(() -> {
                        if (url.equals(target.getTag())) target.setImageBitmap(bitmap);
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private EditText edit(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return field;
    }

    private TextView text(String value, float size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }

    private static final class PendingPhoto {
        final File file;
        PendingPhoto(File file) { this.file = file; }
    }
}
