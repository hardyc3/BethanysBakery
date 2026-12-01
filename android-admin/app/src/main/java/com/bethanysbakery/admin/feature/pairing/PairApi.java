package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.network.PairDeviceRequest;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.Url;

public interface PairApi {
    @POST("")
    Call<PairDeviceResponse> pair(@Url String url, @Body PairDeviceRequest request);
}
