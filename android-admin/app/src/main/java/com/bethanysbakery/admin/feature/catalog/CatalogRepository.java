package com.bethanysbakery.admin.feature.catalog;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.ProblemDetails;
import com.bethanysbakery.admin.feature.menus.Media;

import java.util.List;
import java.util.concurrent.Callable;

import javax.inject.Inject;

import okhttp3.MultipartBody;
import retrofit2.Response;

public final class CatalogRepository {
    private final AdminApi api;

    @Inject
    public CatalogRepository(AdminApi api) {
        this.api = api;
    }

    public ApiCallResult<List<ItemTemplate>> list(Boolean active) {
        return execute(() -> api.listItemTemplates(active).execute(), false);
    }

    public ApiCallResult<ItemTemplate> get(String id) {
        return execute(() -> api.getItemTemplate(id).execute(), false);
    }

    public ApiCallResult<ItemTemplate> create(ItemTemplateWrite write) {
        return execute(() -> api.createItemTemplate(write).execute(), false);
    }

    public ApiCallResult<ItemTemplate> replace(String id, ItemTemplateWrite write) {
        return execute(() -> api.replaceItemTemplate(id, write).execute(), false);
    }

    public ApiCallResult<Void> deactivate(String id) {
        return execute(() -> api.deactivateItemTemplate(id).execute(), true);
    }

    public ApiCallResult<Media> upload(MultipartBody.Part file) {
        return execute(() -> api.uploadMedia(file).execute(), false);
    }

    public ApiCallResult<Void> deleteMedia(String id) {
        return execute(() -> api.deleteMedia(id).execute(), true);
    }

    private <T> ApiCallResult<T> execute(Callable<Response<T>> call, boolean acceptEmptyBody) {
        try {
            Response<T> response = call.call();
            if (response.isSuccessful() && (response.body() != null || acceptEmptyBody)) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(ApiError.fromHttp(
                    response.code(), parseProblem(response.errorBody()),
                    response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    private static ProblemDetails parseProblem(okhttp3.ResponseBody body) {
        if (body == null) return null;
        try {
            String json = body.string();
            return json == null || json.trim().isEmpty()
                    ? null : new com.google.gson.Gson().fromJson(json, ProblemDetails.class);
        } catch (Exception ignored) {
            return null;
        }
    }
}
