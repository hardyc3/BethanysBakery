package com.bethanysbakery.admin.core.network;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.List;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Runs only from scripts/functional-test.sh, against the loopback S9 dummy image. */
@RunWith(AndroidJUnit4.class)
public class S9DummyFunctionalTest {
    private static final String ARG_API_URL = "apiUrl";
    private static final String ARG_DEVICE_KEY = "deviceKey";
    private static final String ARG_ADMIN_TOKEN = "adminToken";

    @Test
    public void dummyDeviceKeyAndAdminTokenReadPairedDevices() throws Exception {
        String apiUrl = InstrumentationRegistry.getArguments().getString(ARG_API_URL);
        String deviceKey = InstrumentationRegistry.getArguments().getString(ARG_DEVICE_KEY);
        String adminToken = InstrumentationRegistry.getArguments().getString(ARG_ADMIN_TOKEN);
        assumeTrue("Run android-admin/scripts/functional-test.sh with the S9 dummy image",
                apiUrl != null && deviceKey != null && adminToken != null);

        HttpUrl baseUrl = HttpUrl.parse(apiUrl);
        assumeTrue("apiUrl must be a valid HTTP URL", baseUrl != null);
        MediaType json = MediaType.parse("application/json");

        OkHttpClient client = new AdminHttpClientFactory(() -> "s9-functional-test", message -> { })
                .create(baseUrl, Collections.emptyList(), false, deviceKey, "1.0.0")
                .newBuilder()
                .addInterceptor(chain -> {
                    okhttp3.Request request = chain.request().newBuilder()
                            .header("Accept", json.toString())
                            .header("Authorization", "Bearer " + adminToken)
                            .build();
                    return chain.proceed(request);
                })
                .build();
        AdminApi api = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(AdminApi.class);

        Response<List<AdminDeviceSummary>> response = api.devices().execute();
        assertTrue("devices call failed with HTTP " + response.code(), response.isSuccessful());
        List<AdminDeviceSummary> devices = response.body();
        assertTrue("Dummy image must have the fixed paired device", devices != null && !devices.isEmpty());
        assertTrue(devices.stream().anyMatch(device -> "ANDROID".equals(device.platform)));
    }
}
