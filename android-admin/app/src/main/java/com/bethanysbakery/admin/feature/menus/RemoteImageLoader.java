package com.bethanysbakery.admin.feature.menus;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.widget.ImageView;

import com.bethanysbakery.admin.core.network.AdminApi;

import java.io.IOException;
import java.util.concurrent.Executor;

import okhttp3.ResponseBody;
import retrofit2.Response;

public final class RemoteImageLoader {
    private static final String TAG = "RemoteImageLoader";

    private RemoteImageLoader() {
    }

    public static void load(ImageView target, Media media, AdminApi api, Executor background) {
        String mediaId = media == null ? null : media.id;
        target.setTag(mediaId);
        target.setImageDrawable(null);
        if (mediaId == null || mediaId.trim().isEmpty()) {
            return;
        }

        background.execute(() -> {
            try {
                Response<ResponseBody> response = api.getMedia(mediaId, 800).execute();
                if (!response.isSuccessful()) {
                    ResponseBody errorBody = response.errorBody();
                    if (errorBody != null) {
                        errorBody.close();
                    }
                    Log.w(TAG, "Photo request failed with HTTP " + response.code());
                    return;
                }
                ResponseBody body = response.body();
                if (body == null) {
                    Log.w(TAG, "Photo request returned no body");
                    return;
                }
                try (ResponseBody responseBody = body) {
                    byte[] bytes = responseBody.bytes();
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bitmap == null) {
                        Log.w(TAG, "Photo response could not be decoded");
                        return;
                    }
                    target.post(() -> {
                        if (mediaId.equals(target.getTag())) target.setImageBitmap(bitmap);
                    });
                }
            } catch (IOException e) {
                Log.w(TAG, "Photo request failed", e);
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "Photo request is invalid", e);
            }
        });
    }
}
