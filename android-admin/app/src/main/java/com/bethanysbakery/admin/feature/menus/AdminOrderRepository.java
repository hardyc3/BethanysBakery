package com.bethanysbakery.admin.feature.menus;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;

import java.util.concurrent.Callable;
import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

import retrofit2.Response;

/** Blocking adapter for admin order APIs. Call from a background executor. */
public final class AdminOrderRepository {
    private final AdminApi api;

    @Inject
    public AdminOrderRepository(AdminApi api) {
        this.api = api;
    }

    public ApiCallResult<OrderModels.OrderList> list(String date, int page, int size) {
        return execute(() -> api.listAdminOrders(date, null, null, page, size).execute(), false);
    }

    public ApiCallResult<OrderModels.AdminOrder> get(String orderId) {
        return execute(() -> api.getAdminOrder(orderId).execute(), false);
    }

    public ApiCallResult<OrderModels.AdminSummary> summary(String date) {
        return execute(() -> api.getAdminSummary(date).execute(), false);
    }

    public ApiCallResult<OrderModels.BakeList> bakeList(String date) {
        return execute(() -> api.getBakeList(date).execute(), false);
    }

    public ApiCallResult<List<OrderModels.AdminOrder>> listAll(String date) {
        List<OrderModels.AdminOrder> orders = new ArrayList<>();
        long total = 0;
        int page = 0;
        while (true) {
            ApiCallResult<OrderModels.OrderList> result = list(date, page++, 200);
            if (result instanceof ApiCallResult.Failure) {
                return new ApiCallResult.Failure<>(
                        ((ApiCallResult.Failure<OrderModels.OrderList>) result).getError());
            }
            OrderModels.OrderList response =
                    ((ApiCallResult.Success<OrderModels.OrderList>) result).getValue();
            int previousSize = orders.size();
            if (response.items != null) orders.addAll(response.items);
            total = response.total;
            if (orders.size() >= total || orders.size() == previousSize) break;
        }
        return new ApiCallResult.Success<>(orders);
    }

    public ApiCallResult<List<MenuSummary>> listPublishedMenus() {
        return execute(() -> api.listMenus(MenuStatus.PUBLISHED).execute(), false);
    }

    public ApiCallResult<Menu> getMenu(String menuId) {
        return execute(() -> api.getMenu(menuId).execute(), false);
    }

    public ApiCallResult<NotificationRecipientPreview> preview(String eventType, String orderId) {
        return preview(eventType, "ORDER", orderId);
    }

    public ApiCallResult<NotificationRecipientPreview> preview(String eventType, String entityType,
                                                               String entityId) {
        NotificationRecipientPreviewRequest request = new NotificationRecipientPreviewRequest(
                eventType, entityType, entityId);
        return execute(() -> api.previewNotificationRecipients(request, 0, 20).execute(), false);
    }

    public ApiCallResult<Void> sendReminder(String menuDateId) {
        return execute(() -> api.sendMenuDateReminder(menuDateId).execute(), true);
    }

    public ApiCallResult<OrderModels.AdminOrder> accept(String orderId) {
        return execute(() -> api.acceptOrder(orderId).execute(), false);
    }

    public ApiCallResult<OrderModels.AdminOrder> reject(String orderId, String reason) {
        return execute(() -> api.rejectOrder(orderId, new OrderModels.ReasonRequest(reason)).execute(),
                false);
    }

    public ApiCallResult<OrderModels.AdminOrder> markReady(String orderId) {
        return execute(() -> api.markOrderReady(orderId).execute(), false);
    }

    public ApiCallResult<OrderModels.AdminOrder> complete(String orderId) {
        return execute(() -> api.markOrderCompleted(orderId).execute(), false);
    }

    public ApiCallResult<OrderModels.AdminOrder> cancel(String orderId, String reason) {
        return execute(() -> api.cancelAdminOrder(orderId, new OrderModels.ReasonRequest(reason))
                .execute(), false);
    }

    public ApiCallResult<Void> delay(String orderId, String reason) {
        return execute(() -> api.notifyOrderDelayed(orderId, new OrderModels.DelayRequest(reason))
                .execute(), true);
    }

    public ApiCallResult<OrderModels.AdminOrder> updatePayment(String orderId, boolean paid,
                                                               String method) {
        return execute(() -> api.updateOrderPayment(orderId,
                new OrderModels.PaymentUpdateRequest(paid, method)).execute(), false);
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

    private static com.bethanysbakery.admin.core.network.ProblemDetails parseProblem(
            okhttp3.ResponseBody body) {
        if (body == null) return null;
        try {
            return new com.google.gson.Gson().fromJson(body.string(),
                    com.bethanysbakery.admin.core.network.ProblemDetails.class);
        } catch (Exception ignored) {
            return null;
        }
    }
}
