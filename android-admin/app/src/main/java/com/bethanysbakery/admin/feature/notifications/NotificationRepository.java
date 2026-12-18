package com.bethanysbakery.admin.feature.notifications;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.ProblemDetails;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreviewRequest;
import com.google.gson.Gson;

import java.util.concurrent.Callable;

import javax.inject.Inject;

import okhttp3.ResponseBody;
import retrofit2.Response;

/** Blocking adapter for Admin Notifications calls. Run on a background executor. */
public final class NotificationRepository {
    private final AdminApi api;

    @Inject
    public NotificationRepository(AdminApi api) {
        this.api = api;
    }

    public ApiCallResult<NotificationModels.NotificationList> list(String status, int page, int size) {
        return execute(() -> api.listNotifications(status, page, size).execute(), false);
    }

    public ApiCallResult<NotificationModels.NotificationItem> retry(String notificationId) {
        return execute(() -> api.retryNotification(notificationId).execute(), false);
    }

    public ApiCallResult<NotificationRecipientPreview> preview(String eventType, String entityType,
                                                               String entityId, int page, int size) {
        return execute(() -> api.previewNotificationRecipients(
                new NotificationRecipientPreviewRequest(eventType, entityType, entityId),
                page, size).execute(), false);
    }

    public ApiCallResult<Void> sendReminder(String menuDateId) {
        return execute(() -> api.sendMenuDateReminder(menuDateId).execute(), true);
    }

    private static <T> ApiCallResult<T> execute(Callable<Response<T>> call, boolean emptyAllowed) {
        try {
            Response<T> response = call.call();
            if (response.isSuccessful() && (response.body() != null || emptyAllowed)) {
                return new ApiCallResult.Success<>(response.body());
            }
            return new ApiCallResult.Failure<>(ApiError.fromHttp(response.code(),
                    parseProblem(response.errorBody()),
                    response.headers().get("X-Request-Id"),
                    response.headers().get("Retry-After")));
        } catch (Exception exception) {
            return new ApiCallResult.Failure<>(ApiError.fromThrowable(exception));
        }
    }

    private static ProblemDetails parseProblem(ResponseBody body) {
        if (body == null) return null;
        try {
            return new Gson().fromJson(body.string(), ProblemDetails.class);
        } catch (Exception ignored) {
            return null;
        }
    }
}
