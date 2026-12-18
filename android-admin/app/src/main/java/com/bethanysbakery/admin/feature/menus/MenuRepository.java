package com.bethanysbakery.admin.feature.menus;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.config.PublicConfig;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;

import javax.inject.Inject;

import retrofit2.Response;

/**
 * Repository for the Admin Menus and Admin Notifications contracts.
 * All calls are blocking Retrofit executions; callers run them on a background thread.
 * The server is the source of truth for counts, status, and validation; the client never
 * optimistically mutates menu or offering state.
 */
public final class MenuRepository {
    private final AdminApi api;
    private final Executor background;

    @Inject
    public MenuRepository(AdminApi api, Executor background) {
        this.api = api;
        this.background = background;
    }

    /**
     * Execute a blocking Retrofit call and map it to ApiCallResult. Successful responses with a
     * body (or, when acceptEmptyBody is true, any 2xx including 204) become Success; everything
     * else (HTTP error codes, exceptions) becomes Failure with the mapped ApiError. Callers run
     * this on a background thread.
     *
     * @param acceptEmptyBody treat a successful response with a null body (e.g. 204) as Success.
     */
    private <T> ApiCallResult<T> execute(Callable<Response<T>> call, boolean acceptEmptyBody) {
        try {
            Response<T> response = call.call();
            if (response.isSuccessful() && (response.body() != null || acceptEmptyBody)) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Public config ---------- */

    public ApiCallResult<PublicConfig> getPublicConfig() {
        return execute(() -> api.getPublicConfig().execute(), false);
    }

    /* ---------- Menus ---------- */

    public ApiCallResult<List<MenuSummary>> listMenus(MenuStatus status) {
        return execute(() -> api.listMenus(status).execute(), false);
    }

    public ApiCallResult<Menu> createMenu(MenuWrite menu) {
        return execute(() -> api.createMenu(menu).execute(), false);
    }

    public ApiCallResult<Menu> getMenu(String menuId) {
        return execute(() -> api.getMenu(menuId).execute(), false);
    }

    public ApiCallResult<Menu> updateMenu(String menuId, MenuWrite menu) {
        return execute(() -> api.updateMenu(menuId, menu).execute(), false);
    }

    public ApiCallResult<Void> deleteDraftMenu(String menuId) {
        return execute(() -> api.deleteDraftMenu(menuId).execute(), true);
    }

    public ApiCallResult<Menu> publishMenu(String menuId, PublishMenuRequest request) {
        return execute(() -> api.publishMenu(menuId, request).execute(), false);
    }

    public ApiCallResult<Menu> cancelMenu(String menuId, CancelMenuRequest request) {
        return execute(() -> api.cancelMenu(menuId, request).execute(), false);
    }

    /* ---------- Menu dates ---------- */

    public ApiCallResult<MenuDate> addMenuDate(String menuId, MenuDateWrite date) {
        return execute(() -> api.addMenuDate(menuId, date).execute(), false);
    }

    public ApiCallResult<MenuDate> getMenuDate(String menuDateId) {
        return execute(() -> api.getMenuDate(menuDateId).execute(), false);
    }

    public ApiCallResult<MenuDate> updateMenuDate(String menuDateId, MenuDateWrite date) {
        return execute(() -> api.updateMenuDate(menuDateId, date).execute(), false);
    }

    public ApiCallResult<Void> deleteDraftMenuDate(String menuDateId) {
        return execute(() -> api.deleteDraftMenuDate(menuDateId).execute(), true);
    }

    public ApiCallResult<MenuDate> cancelMenuDate(String menuDateId, CancelMenuDateRequest request) {
        return execute(() -> api.cancelMenuDate(menuDateId, request).execute(), false);
    }

    /* ---------- Pickup windows ---------- */

    public ApiCallResult<PickupWindow> createPickupWindow(String menuDateId,
                                                          PickupWindowWrite window) {
        return execute(() -> api.createPickupWindow(menuDateId, window).execute(), false);
    }

    public ApiCallResult<PickupWindow> updatePickupWindow(String windowId,
                                                          PickupWindowWrite window) {
        return execute(() -> api.updatePickupWindow(windowId, window).execute(), false);
    }

    public ApiCallResult<Void> deletePickupWindow(String windowId) {
        return execute(() -> api.deletePickupWindow(windowId).execute(), true);
    }

    /* ---------- Offerings ---------- */

    public ApiCallResult<List<Offering>> listOfferings(String menuDateId) {
        return execute(() -> api.listOfferings(menuDateId).execute(), false);
    }

    public ApiCallResult<Offering> createOffering(String menuDateId, OfferingWrite offering) {
        return execute(() -> api.createOffering(menuDateId, offering).execute(), false);
    }

    public ApiCallResult<Offering> updateOffering(String offeringId, OfferingWrite offering) {
        return execute(() -> api.updateOffering(offeringId, offering).execute(), false);
    }

    public ApiCallResult<Offering> getOffering(String offeringId) {
        return execute(() -> api.getOffering(offeringId).execute(), false);
    }

    public ApiCallResult<Void> cancelOffering(String offeringId) {
        return execute(() -> api.cancelOffering(offeringId).execute(), true);
    }

    /* ---------- Notifications ---------- */

    public ApiCallResult<NotificationRecipientPreview> previewNotificationRecipients(
            NotificationRecipientPreviewRequest request) {
        return previewNotificationRecipients(request, 0, 20);
    }

    public ApiCallResult<NotificationRecipientPreview> previewNotificationRecipients(
            NotificationRecipientPreviewRequest request, int page, int size) {
        return execute(() -> api.previewNotificationRecipients(request, page, size).execute(), false);
    }

    private static ApiError apiError(retrofit2.Response<?> response) {
        return ApiError.fromHttp(response.code(),
                parseProblem(response.errorBody()),
                response.headers().get("X-Request-Id"),
                response.headers().get("Retry-After"));
    }

    private static com.bethanysbakery.admin.core.network.ProblemDetails parseProblem(
            okhttp3.ResponseBody body) {
        if (body == null) return null;
        try {
            String json = body.string();
            if (json == null || json.trim().isEmpty()) return null;
            return new com.google.gson.Gson().fromJson(
                    json, com.bethanysbakery.admin.core.network.ProblemDetails.class);
        } catch (Exception ignored) {
            return null;
        }
    }
}
