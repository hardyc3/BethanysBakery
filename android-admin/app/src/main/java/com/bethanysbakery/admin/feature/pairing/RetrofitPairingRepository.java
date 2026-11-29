package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.ApiError;
import com.bethanysbakery.admin.core.network.ApiErrorMapper;
import com.bethanysbakery.admin.core.network.AdminHttpClientFactory;
import com.bethanysbakery.admin.core.network.HttpUrlExt;
import com.bethanysbakery.admin.core.network.PairDeviceRequest;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;
import com.bethanysbakery.admin.core.network.ProblemDetails;
import com.bethanysbakery.admin.core.security.KeyMaterial;

import com.google.gson.Gson;

import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitPairingRepository implements PairingRepository {
    private final AdminBuildConfig config;
    private final AdminHttpClientFactory clientFactory;
    private final Gson gson;

    public RetrofitPairingRepository(AdminBuildConfig config, AdminHttpClientFactory clientFactory, Gson gson) {
        this.config = config;
        this.clientFactory = clientFactory;
        this.gson = gson;
    }

    @Override
    public ApiCallResult<PairDeviceResponse> pair(PairingInput input, KeyMaterial keyMaterial, String deviceName) {
        okhttp3.OkHttpClient client = clientFactory.create(
                input.getApiUrl(), config.getPins(), config.isPinningEnabled(), null, config.getAppVersion());
        PairApi api = new Retrofit.Builder()
                .baseUrl(HttpUrlExt.asApiBaseUrl(input.getApiUrl()))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(PairApi.class);
        try {
            Response<PairDeviceResponse> response = api.pair(
                    input.getPairUrl().toString(),
                    new PairDeviceRequest(input.getCode(), deviceName, keyMaterial.publicKeyPem,
                            keyMaterial.csrPem, config.getAppVersion()))
                    .execute();
            PairDeviceResponse body = response.body();
            if (response.isSuccessful() && body != null && body.isComplete()) {
                return new ApiCallResult.Success<>(body);
            }
            if (response.isSuccessful()) {
                return new ApiCallResult.Failure<>(new ApiError(
                        "EMPTY_RESPONSE", response.code(), "Empty response", "The server returned an incomplete pairing result."));
            }
            return new ApiCallResult.Failure<>(mapError(response));
        } catch (Throwable throwable) {
            return new ApiCallResult.Failure<>(ApiErrorMapper.fromThrowable(throwable));
        }
    }

    private ApiError mapError(Response<PairDeviceResponse> response) {
        ProblemDetails problem = null;
        try {
            okhttp3.ResponseBody errorBody = response.errorBody();
            if (errorBody != null) problem = gson.fromJson(errorBody.string(), ProblemDetails.class);
        } catch (Exception ignored) {
            // Keep the default error when the server returned a non-Problem body.
        }
        return ApiError.fromHttp(response.code(), problem,
                response.headers().get("X-Request-Id"), response.headers().get("Retry-After"));
    }
}
