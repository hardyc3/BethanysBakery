package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to create or update a pickup window (docs/api/openapi.yaml PickupWindowWrite). */
public final class PickupWindowWrite {
    @SerializedName("label")
    public final String label;
    @SerializedName("startAt")
    public final String startAt;
    @SerializedName("endAt")
    public final String endAt;
    @SerializedName("maxOrders")
    public final Integer maxOrders;

    public PickupWindowWrite(String label, String startAt, String endAt, Integer maxOrders) {
        this.label = label;
        this.startAt = startAt;
        this.endAt = endAt;
        this.maxOrders = maxOrders;
    }
}
