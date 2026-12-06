package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** A pickup window on a bake date (docs/api/openapi.yaml PickupWindow). */
public final class PickupWindow {
    @SerializedName("id")
    public final String id;
    @SerializedName("menuDateId")
    public final String menuDateId;
    @SerializedName("label")
    public final String label;
    @SerializedName("startAt")
    public final String startAt;
    @SerializedName("endAt")
    public final String endAt;
    @SerializedName("maxOrders")
    public final Integer maxOrders;
    @SerializedName("reservedOrders")
    public final Integer reservedOrders;
    @SerializedName("availableCapacity")
    public final Integer availableCapacity;
    @SerializedName("orderCutoffAt")
    public final String orderCutoffAt;
    @SerializedName("status")
    public final String status;
    @SerializedName("version")
    public final Integer version;

    public PickupWindow(String id, String menuDateId, String label, String startAt,
                        String endAt, Integer maxOrders, Integer reservedOrders,
                        Integer availableCapacity, String orderCutoffAt, String status,
                        Integer version) {
        this.id = id;
        this.menuDateId = menuDateId;
        this.label = label;
        this.startAt = startAt;
        this.endAt = endAt;
        this.maxOrders = maxOrders;
        this.reservedOrders = reservedOrders == null ? 0 : reservedOrders;
        this.availableCapacity = availableCapacity;
        this.orderCutoffAt = orderCutoffAt;
        this.status = status;
        this.version = version;
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
