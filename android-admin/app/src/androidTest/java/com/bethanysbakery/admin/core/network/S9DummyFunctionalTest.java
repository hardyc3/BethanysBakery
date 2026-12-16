package com.bethanysbakery.admin.core.network;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreviewRequest;
import com.bethanysbakery.admin.feature.menus.RecipientPreviewItem;
import com.bethanysbakery.admin.feature.notifications.NotificationModels;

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
    private static final String ARG_MENU_ID = "menuId";

    @Test
    public void dummyDeviceKeyAndAdminTokenReadPairedDevices() throws Exception {
        AdminApi api = adminApi();

        Response<List<AdminDeviceSummary>> response = api.devices().execute();
        assertTrue("devices call failed with HTTP " + response.code(), response.isSuccessful());
        List<AdminDeviceSummary> devices = response.body();
        assertTrue("Dummy image must have the fixed paired device", devices != null && !devices.isEmpty());
        assertTrue(devices.stream().anyMatch(device -> "ANDROID".equals(device.platform)));
    }

    @Test
    public void adminQueueAndMaskedRecipientPreviewRoundTrip() throws Exception {
        AdminApi api = adminApi();
        String menuId = InstrumentationRegistry.getArguments().getString(ARG_MENU_ID);
        assumeTrue("functional script must pass the seeded menu id", menuId != null);

        Response<NotificationModels.NotificationList> queue =
                api.listNotifications("QUEUED", 0, 20).execute();
        assertTrue("queue call failed with HTTP " + queue.code(), queue.isSuccessful());
        assertNotNull("queue body must decode", queue.body());

        Response<NotificationRecipientPreview> preview = api.previewNotificationRecipients(
                new NotificationRecipientPreviewRequest("MENU_PUBLISHED", "MENU", menuId),
                0, 20).execute();
        assertTrue("preview call failed with HTTP " + preview.code(), preview.isSuccessful());
        assertNotNull("preview body must decode", preview.body());
        assertTrue("seeded customer must be eligible",
                preview.body().customerCount >= 1);
        for (RecipientPreviewItem item : preview.body().items) {
            if (item.emailMasked != null) {
                assertTrue("email must be masked", item.emailMasked.contains("*"));
                assertFalse("raw dummy email must never reach the client",
                        item.emailMasked.contains("customer@dummy.local"));
            }
        }
    }

    private AdminApi adminApi() {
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
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(AdminApi.class);
    }
}
