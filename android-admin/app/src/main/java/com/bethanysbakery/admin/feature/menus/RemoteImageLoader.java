package com.bethanysbakery.admin.feature.menus;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.widget.ImageView;

import java.io.IOException;
import java.util.concurrent.Executor;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

final class RemoteImageLoader {
    private static final String TAG = "RemoteImageLoader";
    private static final OkHttpClient CLIENT = new OkHttpClient();

    private RemoteImageLoader() {
    }

    static void load(ImageView target, String url, Executor background) {
        target.setTag(url);
        target.setImageDrawable(null);
        if (url == null || url.trim().isEmpty()) return;

        background.execute(() -> {
            try {
                Request request = new Request.Builder().url(url).get().build();
                try (Response response = CLIENT.newCall(request).execute()) {
                    if (!response.isSuccessful() || response.body() == null) {
                        Log.w(TAG, "Photo request failed with HTTP " + response.code());
                        return;
                    }
                    byte[] bytes = response.body().bytes();
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bitmap == null) {
                        Log.w(TAG, "Photo response could not be decoded");
                        return;
                    }
                    target.post(() -> {
                        if (url.equals(target.getTag())) target.setImageBitmap(bitmap);
                    });
                }
            } catch (IOException e) {
                Log.w(TAG, "Photo request failed", e);
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "Photo URL is invalid", e);
            }
        });
    }
}
