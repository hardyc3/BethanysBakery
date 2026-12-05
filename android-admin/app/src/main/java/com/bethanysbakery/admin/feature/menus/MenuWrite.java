package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to create or update a draft menu (docs/api/openapi.yaml MenuWrite). */
public final class MenuWrite {
    @SerializedName("title")
    public final String title;
    @SerializedName("notes")
    public final String notes;

    public MenuWrite(String title, String notes) {
        this.title = title;
        this.notes = notes;
    }
}
