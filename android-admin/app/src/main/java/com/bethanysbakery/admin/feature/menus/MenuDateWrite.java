package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to add or update a draft bake date (docs/api/openapi.yaml MenuDateWrite). */
public final class MenuDateWrite {
    @SerializedName("bakeDate")
    public final String bakeDate;

    public MenuDateWrite(String bakeDate) {
        this.bakeDate = bakeDate;
    }
}
