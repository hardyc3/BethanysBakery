package com.bethanysbakery.admin.core.network;

import com.bethanysbakery.admin.feature.config.PublicConfig;
import com.bethanysbakery.admin.feature.catalog.ItemTemplate;
import com.bethanysbakery.admin.feature.catalog.ItemTemplateWrite;
import com.bethanysbakery.admin.feature.menus.CancelMenuDateRequest;
import com.bethanysbakery.admin.feature.menus.CancelMenuRequest;
import com.bethanysbakery.admin.feature.menus.Menu;
import com.bethanysbakery.admin.feature.menus.MenuDate;
import com.bethanysbakery.admin.feature.menus.MenuDateWrite;
import com.bethanysbakery.admin.feature.menus.MenuStatus;
import com.bethanysbakery.admin.feature.menus.MenuSummary;
import com.bethanysbakery.admin.feature.menus.MenuWrite;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreviewRequest;
import com.bethanysbakery.admin.feature.menus.OrderModels;
import com.bethanysbakery.admin.feature.menus.Offering;
import com.bethanysbakery.admin.feature.menus.OfferingWrite;
import com.bethanysbakery.admin.feature.menus.PickupWindow;
import com.bethanysbakery.admin.feature.menus.PickupWindowWrite;
import com.bethanysbakery.admin.feature.menus.PublishMenuRequest;
import com.bethanysbakery.admin.feature.notifications.NotificationModels;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Body;
import retrofit2.http.Query;
import retrofit2.http.Multipart;
import retrofit2.http.Part;
import retrofit2.http.Streaming;
import okhttp3.MultipartBody;
import okhttp3.ResponseBody;

/**
 * Admin API contract (docs/api/openapi.yaml: Admin Auth, Admin Devices, Admin Menus, Admin Notifications).
 * All calls require the device API key; bearer-authorised calls also send Authorization: Bearer.
 */
public interface AdminApi {
    @POST("auth/login")
    Call<AdminSession> loginAdmin(@Body AdminLoginRequest request);

    @POST("auth/refresh")
    Call<AdminSession> refreshAdminSession(@Body RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logoutAdmin();

    @GET("me")
    Call<AdminProfile> getAdminProfile();

    @GET("devices")
    Call<List<AdminDeviceSummary>> listAdminDevices();

    @DELETE("devices/{deviceId}")
    Call<Void> revokeAdminDevice(@Path("deviceId") String deviceId);

    @GET("devices")
    Call<List<AdminDeviceSummary>> devices();

    // --- Public config (pickup address, public menu URL, timezone) ---
    @GET("config")
    Call<PublicConfig> getPublicConfig();

    // --- Admin Menus ---

    @GET("menus")
    Call<List<MenuSummary>> listMenus(@Query("status") MenuStatus status);

    @POST("menus")
    Call<Menu> createMenu(@Body MenuWrite menu);

    @GET("menus/{menuId}")
    Call<Menu> getMenu(@Path("menuId") String menuId);

    @PUT("menus/{menuId}")
    Call<Menu> updateMenu(@Path("menuId") String menuId, @Body MenuWrite menu);

    @DELETE("menus/{menuId}")
    Call<Void> deleteDraftMenu(@Path("menuId") String menuId);

    @POST("menus/{menuId}/publish")
    Call<Menu> publishMenu(@Path("menuId") String menuId, @Body PublishMenuRequest request);

    @POST("menus/{menuId}/cancel")
    Call<Menu> cancelMenu(@Path("menuId") String menuId, @Body CancelMenuRequest request);

    @POST("menus/{menuId}/dates")
    Call<MenuDate> addMenuDate(@Path("menuId") String menuId, @Body MenuDateWrite date);

    @GET("menu-dates/{menuDateId}")
    Call<MenuDate> getMenuDate(@Path("menuDateId") String menuDateId);

    @PUT("menu-dates/{menuDateId}")
    Call<MenuDate> updateMenuDate(@Path("menuDateId") String menuDateId, @Body MenuDateWrite date);

    @DELETE("menu-dates/{menuDateId}")
    Call<Void> deleteDraftMenuDate(@Path("menuDateId") String menuDateId);

    @POST("menu-dates/{menuDateId}/cancel")
    Call<MenuDate> cancelMenuDate(@Path("menuDateId") String menuDateId, @Body CancelMenuDateRequest request);

    @POST("menu-dates/{menuDateId}/remind")
    Call<Void> sendMenuDateReminder(@Path("menuDateId") String menuDateId);

    @POST("menu-dates/{menuDateId}/pickup-windows")
    Call<PickupWindow> createPickupWindow(@Path("menuDateId") String menuDateId, @Body PickupWindowWrite window);

    @PUT("pickup-windows/{windowId}")
    Call<PickupWindow> updatePickupWindow(@Path("windowId") String windowId, @Body PickupWindowWrite window);

    @DELETE("pickup-windows/{windowId}")
    Call<Void> deletePickupWindow(@Path("windowId") String windowId);

    @GET("menu-dates/{menuDateId}/offerings")
    Call<List<Offering>> listOfferings(@Path("menuDateId") String menuDateId);

    @POST("menu-dates/{menuDateId}/offerings")
    Call<Offering> createOffering(@Path("menuDateId") String menuDateId, @Body OfferingWrite offering);

    @PUT("offerings/{offeringId}")
    Call<Offering> updateOffering(@Path("offeringId") String offeringId, @Body OfferingWrite offering);

    @GET("offerings/{offeringId}")
    Call<Offering> getOffering(@Path("offeringId") String offeringId);

    @DELETE("offerings/{offeringId}")
    Call<Void> cancelOffering(@Path("offeringId") String offeringId);

    // --- Admin Notifications ---

    @POST("notifications/recipient-preview")
    Call<NotificationRecipientPreview> previewNotificationRecipients(
            @Body NotificationRecipientPreviewRequest request,
            @Query("page") Integer page,
            @Query("size") Integer size);

    @GET("notifications")
    Call<NotificationModels.NotificationList> listNotifications(@Query("status") String status,
                                                                @Query("page") Integer page,
                                                                @Query("size") Integer size);

    @POST("notifications/{notificationId}/retry")
    Call<NotificationModels.NotificationItem> retryNotification(
            @Path("notificationId") String notificationId);

    // --- Admin Orders ---

    @GET("orders")
    Call<OrderModels.OrderList> listAdminOrders(@Query("date") String date,
                                                @Query("status") String status,
                                                @Query("paymentStatus") String paymentStatus,
                                                @Query("page") Integer page,
                                                @Query("size") Integer size);

    @GET("orders/{orderId}")
    Call<OrderModels.AdminOrder> getAdminOrder(@Path("orderId") String orderId);

    @POST("orders/{orderId}/accept")
    Call<OrderModels.AdminOrder> acceptOrder(@Path("orderId") String orderId);

    @POST("orders/{orderId}/reject")
    Call<OrderModels.AdminOrder> rejectOrder(@Path("orderId") String orderId,
                                             @Body OrderModels.ReasonRequest request);

    @POST("orders/{orderId}/ready")
    Call<OrderModels.AdminOrder> markOrderReady(@Path("orderId") String orderId);

    @POST("orders/{orderId}/completed")
    Call<OrderModels.AdminOrder> markOrderCompleted(@Path("orderId") String orderId);

    @POST("orders/{orderId}/cancel")
    Call<OrderModels.AdminOrder> cancelAdminOrder(@Path("orderId") String orderId,
                                                  @Body OrderModels.ReasonRequest request);

    @POST("orders/{orderId}/delay")
    Call<Void> notifyOrderDelayed(@Path("orderId") String orderId,
                                  @Body OrderModels.DelayRequest request);

    @PUT("orders/{orderId}/payment")
    Call<OrderModels.AdminOrder> updateOrderPayment(@Path("orderId") String orderId,
                                                   @Body OrderModels.PaymentUpdateRequest request);

    @GET("summary")
    Call<OrderModels.AdminSummary> getAdminSummary(@Query("date") String date);

    @GET("bake-list")
    Call<OrderModels.BakeList> getBakeList(@Query("date") String date);

    // --- Admin Catalog ---

    @GET("item-templates")
    Call<List<ItemTemplate>> listItemTemplates(@Query("active") Boolean active);

    @POST("item-templates")
    Call<ItemTemplate> createItemTemplate(@Body ItemTemplateWrite template);

    @GET("item-templates/{templateId}")
    Call<ItemTemplate> getItemTemplate(@Path("templateId") String templateId);

    @PUT("item-templates/{templateId}")
    Call<ItemTemplate> replaceItemTemplate(@Path("templateId") String templateId,
                                           @Body ItemTemplateWrite template);

    @DELETE("item-templates/{templateId}")
    Call<Void> deactivateItemTemplate(@Path("templateId") String templateId);

    @Multipart
    @POST("media")
    Call<com.bethanysbakery.admin.feature.menus.Media> uploadMedia(
            @Part MultipartBody.Part file);

    @DELETE("media/{mediaId}")
    Call<Void> deleteMedia(@Path("mediaId") String mediaId);

    @Streaming
    @GET("/api/v1/media/{mediaId}")
    Call<ResponseBody> getMedia(@Path("mediaId") String mediaId, @Query("size") Integer size);
}
