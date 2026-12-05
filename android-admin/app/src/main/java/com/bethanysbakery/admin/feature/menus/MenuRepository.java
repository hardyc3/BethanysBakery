package com.bethanysbakery.admin.feature.menus;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.feature.config.PublicConfig;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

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

    public Executor background() {
        return background;
    }

    /* ---------- Public config ---------- */

    public ApiCallResult<PublicConfig> getPublicConfig() {
        try {
            retrofit2.Response<PublicConfig> response = api.getPublicConfig().execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Menus ---------- */

    public ApiCallResult<List<MenuSummary>> listMenus(MenuStatus status) {
        try {
            retrofit2.Response<List<MenuSummary>> response = api.listMenus(status).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Menu> createMenu(MenuWrite menu) {
        try {
            retrofit2.Response<Menu> response = api.createMenu(menu).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Menu> getMenu(String menuId) {
        try {
            retrofit2.Response<Menu> response = api.getMenu(menuId).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Menu> updateMenu(String menuId, MenuWrite menu) {
        try {
            retrofit2.Response<Menu> response = api.updateMenu(menuId, menu).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Void> deleteDraftMenu(String menuId) {
        try {
            retrofit2.Response<Void> response = api.deleteDraftMenu(menuId).execute();
            if (response.isSuccessful() || response.code() == 204) {
                return new ApiCallResult.Success<>(null);
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Menu> publishMenu(String menuId, PublishMenuRequest request) {
        try {
            retrofit2.Response<Menu> response = api.publishMenu(menuId, request).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Menu> cancelMenu(String menuId, CancelMenuRequest request) {
        try {
            retrofit2.Response<Menu> response = api.cancelMenu(menuId, request).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Menu dates ---------- */

    public ApiCallResult<MenuDate> addMenuDate(String menuId, MenuDateWrite date) {
        try {
            retrofit2.Response<MenuDate> response = api.addMenuDate(menuId, date).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<MenuDate> getMenuDate(String menuDateId) {
        try {
            retrofit2.Response<MenuDate> response = api.getMenuDate(menuDateId).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<MenuDate> updateMenuDate(String menuDateId, MenuDateWrite date) {
        try {
            retrofit2.Response<MenuDate> response = api.updateMenuDate(menuDateId, date).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Void> deleteDraftMenuDate(String menuDateId) {
        try {
            retrofit2.Response<Void> response = api.deleteDraftMenuDate(menuDateId).execute();
            if (response.isSuccessful() || response.code() == 204) {
                return new ApiCallResult.Success<>(null);
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<MenuDate> cancelMenuDate(String menuDateId, CancelMenuDateRequest request) {
        try {
            retrofit2.Response<MenuDate> response = api.cancelMenuDate(menuDateId, request).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Pickup windows ---------- */

    public ApiCallResult<PickupWindow> createPickupWindow(String menuDateId,
                                                          PickupWindowWrite window) {
        try {
            retrofit2.Response<PickupWindow> response =
                    api.createPickupWindow(menuDateId, window).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<PickupWindow> updatePickupWindow(String windowId,
                                                          PickupWindowWrite window) {
        try {
            retrofit2.Response<PickupWindow> response =
                    api.updatePickupWindow(windowId, window).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Void> deletePickupWindow(String windowId) {
        try {
            retrofit2.Response<Void> response = api.deletePickupWindow(windowId).execute();
            if (response.isSuccessful() || response.code() == 204) {
                return new ApiCallResult.Success<>(null);
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Offerings ---------- */

    public ApiCallResult<List<Offering>> listOfferings(String menuDateId) {
        try {
            retrofit2.Response<List<Offering>> response = api.listOfferings(menuDateId).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Offering> createOffering(String menuDateId, OfferingWrite offering) {
        try {
            retrofit2.Response<Offering> response =
                    api.createOffering(menuDateId, offering).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    public ApiCallResult<Offering> updateOffering(String offeringId, OfferingWrite offering) {
        try {
            retrofit2.Response<Offering> response =
                    api.updateOffering(offeringId, offering).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
    }

    /* ---------- Notifications ---------- */

    public ApiCallResult<NotificationRecipientPreview> previewNotificationRecipients(
            NotificationRecipientPreviewRequest request) {
        try {
            retrofit2.Response<NotificationRecipientPreview> response =
                    api.previewNotificationRecipients(request).execute();
            if (response.isSuccessful() && response.body() != null) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(apiError(response));
        } catch (Exception e) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(e));
        }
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

    public static final class EmptyResult {
        private EmptyResult() {
        }
    }

    public static List<MenuSummary> emptyMenuSummaries() {
        return Collections.emptyList();
    }
}
