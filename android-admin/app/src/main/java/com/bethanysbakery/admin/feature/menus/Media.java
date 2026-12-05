package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

/** Image asset metadata (docs/api/openapi.yaml Media). */
public final class Media {
    @SerializedName("id")
    public final String id;
    @SerializedName("url")
    public final String url;
    @SerializedName("width")
    public final Integer width;
    @SerializedName("height")
    public final Integer height;
    @SerializedName("sizeBytes")
    public final Integer sizeBytes;
    @SerializedName("variants")
    public final Map<String, String> variants;

    public Media(String id, String url, Integer width, Integer height,
                 Integer sizeBytes, Map<String, String> variants) {
        this.id = id;
        this.url = url;
        this.width = width;
        this.height = height;
        this.sizeBytes = sizeBytes;
        this.variants = variants == null ? java.util.Collections.emptyMap() : variants;
    }
}
