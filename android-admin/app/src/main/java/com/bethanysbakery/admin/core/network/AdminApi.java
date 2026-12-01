package com.bethanysbakery.admin.core.network;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;

/** A1-owned smoke endpoint: device-key + admin bearer proves the paired client works. */
public interface AdminApi {
    @GET("devices")
    Call<List<AdminDeviceSummary>> devices();
}
