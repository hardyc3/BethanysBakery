package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Lightweight menu row for the Menus tab list (docs/api/openapi.yaml MenuSummary). */
public final class MenuSummary {
    @SerializedName("id")
    public final String id;
    @SerializedName("title")
    public final String title;
    @SerializedName("status")
    public final MenuStatus status;
    @SerializedName("firstBakeDate")
    public final String firstBakeDate;
    @SerializedName("dates")
    public final List<String> dates;
    @SerializedName("publishedAt")
    public final String publishedAt;
    @SerializedName("updatedAt")
    public final String updatedAt;

    public MenuSummary(String id, String title, MenuStatus status, String firstBakeDate,
                       List<String> dates, String publishedAt, String updatedAt) {
        this.id = id;
        this.title = title;
        this.status = status;
        this.firstBakeDate = firstBakeDate;
        this.dates = dates == null ? java.util.Collections.emptyList() : dates;
        this.publishedAt = publishedAt;
        this.updatedAt = updatedAt;
    }
}
