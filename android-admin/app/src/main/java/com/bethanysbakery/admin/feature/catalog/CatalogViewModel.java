package com.bethanysbakery.admin.feature.catalog;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.menus.Media;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import okhttp3.MultipartBody;

@HiltViewModel
public final class CatalogViewModel extends ViewModel {
    public interface UiPoster {
        void post(Runnable work);
    }

    public static final class UiState {
        public final List<ItemTemplate> templates;
        public final ItemTemplate editorTemplate;
        public final boolean loading;
        public final ApiError error;
        public final boolean saving;
        public final ApiError saveError;
        public final String saveMessage;
        public final boolean unsaved;
        public final Media uploadedMedia;
        public final boolean uploading;
        public final ApiError uploadError;

        public UiState(List<ItemTemplate> templates, ItemTemplate editorTemplate, boolean loading,
                       ApiError error, boolean saving, ApiError saveError, String saveMessage,
                       boolean unsaved, Media uploadedMedia, boolean uploading,
                       ApiError uploadError) {
            this.templates = templates;
            this.editorTemplate = editorTemplate;
            this.loading = loading;
            this.error = error;
            this.saving = saving;
            this.saveError = saveError;
            this.saveMessage = saveMessage;
            this.unsaved = unsaved;
            this.uploadedMedia = uploadedMedia;
            this.uploading = uploading;
            this.uploadError = uploadError;
        }
    }

    private final CatalogRepository repository;
    private final Executor background;
    private final UiPoster ui;
    private final MutableLiveData<UiState> state =
            new MutableLiveData<>(new UiState(Collections.emptyList(), null, false, null,
                    false, null, null, false, null, false, null));
    private UiState last = state.getValue();

    @Inject
    public CatalogViewModel(CatalogRepository repository) {
        this(repository, java.util.concurrent.Executors.newSingleThreadExecutor(),
                runnable -> new android.os.Handler(android.os.Looper.getMainLooper()).post(runnable));
    }

    public CatalogViewModel(CatalogRepository repository, Executor background, UiPoster ui) {
        this.repository = repository;
        this.background = background;
        this.ui = ui;
    }

    public LiveData<UiState> getState() {
        return state;
    }

    public UiState getLastState() {
        return last;
    }

    private void set(UiState next) {
        last = next;
        state.setValue(next);
    }

    public void list(Boolean active) {
        set(new UiState(last.templates, last.editorTemplate, true, null, false, null, null,
                last.unsaved, last.uploadedMedia, last.uploading, last.uploadError));
        background.execute(() -> {
            ApiCallResult<List<ItemTemplate>> result = repository.list(active);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    set(new UiState(((ApiCallResult.Success<List<ItemTemplate>>) result).getValue(),
                            last.editorTemplate, false, null, false, null, null, last.unsaved,
                            last.uploadedMedia, last.uploading, null));
                } else {
                    set(new UiState(last.templates, last.editorTemplate, false,
                            ((ApiCallResult.Failure<List<ItemTemplate>>) result).getError(),
                            false, null, null, last.unsaved, last.uploadedMedia, false, null));
                }
            });
        });
    }

    public void open(String id) {
        set(new UiState(last.templates, last.editorTemplate, true, null, false, null, null,
                last.unsaved, last.uploadedMedia, false, null));
        background.execute(() -> {
            ApiCallResult<ItemTemplate> result = repository.get(id);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    ItemTemplate template = ((ApiCallResult.Success<ItemTemplate>) result).getValue();
                    set(new UiState(last.templates, template, false, null, false, null, null,
                            false, template.photo, false, null));
                } else {
                    set(new UiState(last.templates, null, false,
                            ((ApiCallResult.Failure<ItemTemplate>) result).getError(),
                            false, null, null, false, null, false, null));
                }
            });
        });
    }

    public void markUnsaved(boolean unsaved) {
        set(new UiState(last.templates, last.editorTemplate, last.loading, last.error,
                last.saving, last.saveError, last.saveMessage, unsaved, last.uploadedMedia,
                last.uploading, last.uploadError));
    }

    public void save(String id, ItemTemplateWrite write) {
        if (last.saving || last.uploading) return;
        List<String> errors = ItemTemplateValidator.validationErrors(write);
        if (!errors.isEmpty()) {
            set(new UiState(last.templates, last.editorTemplate, false, null, false,
                    new ApiError("VALIDATION_ERROR", 400, "Fix validation errors",
                            String.join("; ", errors)), null, true, last.uploadedMedia, false, null));
            return;
        }
        set(new UiState(last.templates, last.editorTemplate, false, null, true, null, null,
                true, last.uploadedMedia, last.uploading, null));
        background.execute(() -> {
            ApiCallResult<ItemTemplate> result = id == null
                    ? repository.create(write) : repository.replace(id, write);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    ItemTemplate saved = ((ApiCallResult.Success<ItemTemplate>) result).getValue();
                    set(new UiState(last.templates, saved, false, null, false, null,
                            "Item template saved", false, saved.photo, false, null));
                    list(null);
                } else {
                    set(new UiState(last.templates, last.editorTemplate, false, null, false,
                            ((ApiCallResult.Failure<ItemTemplate>) result).getError(), null,
                            true, last.uploadedMedia, false, null));
                }
            });
        });
    }

    public void upload(MultipartBody.Part part) {
        if (last.uploading || last.saving) return;
        set(new UiState(last.templates, last.editorTemplate, last.loading, last.error,
                last.saving, last.saveError, null, true, last.uploadedMedia, true, null));
        background.execute(() -> {
            ApiCallResult<Media> result = repository.upload(part);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    Media media = ((ApiCallResult.Success<Media>) result).getValue();
                    set(new UiState(last.templates, last.editorTemplate, false, null, false, null,
                            "Photo uploaded", true, media, false, null));
                } else {
                    set(new UiState(last.templates, last.editorTemplate, false, null, false, null,
                            null, true, last.uploadedMedia, false,
                            ((ApiCallResult.Failure<Media>) result).getError()));
                }
            });
        });
    }

    public void deactivate(String id) {
        set(new UiState(last.templates, last.editorTemplate, last.loading, last.error,
                true, null, null, last.unsaved, last.uploadedMedia, false, null));
        background.execute(() -> {
            ApiCallResult<Void> result = repository.deactivate(id);
            ui.post(() -> {
                if (result instanceof ApiCallResult.Success) {
                    set(new UiState(last.templates, null, false, null, false, null,
                            "Item template deactivated", false, null, false, null));
                    list(null);
                } else {
                    set(new UiState(last.templates, last.editorTemplate, false, null, false,
                            ((ApiCallResult.Failure<Void>) result).getError(), null,
                            last.unsaved, last.uploadedMedia, false, null));
                }
            });
        });
    }

    public void clearEditor() {
        set(new UiState(last.templates, null, false, null, false, null, null,
                false, null, false, null));
    }

    public void clearPhoto() {
        set(new UiState(last.templates, last.editorTemplate, last.loading, last.error,
                last.saving, last.saveError, last.saveMessage, true, null,
                last.uploading, last.uploadError));
    }
}
