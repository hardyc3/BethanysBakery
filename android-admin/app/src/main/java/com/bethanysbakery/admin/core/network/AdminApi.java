package com.bethanysbakery.admin.core.network;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Body;

/**
 * Admin API contract (docs/api/openapi.yaml: Admin Auth, Admin Devices, getAdminProfile).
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
}
