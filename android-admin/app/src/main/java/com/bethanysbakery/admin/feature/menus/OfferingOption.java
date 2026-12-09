package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** A customization option in an offering snapshot. */
public final class OfferingOption {
    @SerializedName("id")
    public final String id;
    @SerializedName("name")
    public final String name;
    @SerializedName("priceDeltaCents")
    public final int priceDeltaCents;
    @SerializedName("available")
    public final boolean available;
    @SerializedName("sortOrder")
    public final int sortOrder;

    public OfferingOption(String id, String name, int priceDeltaCents,
                          boolean available, int sortOrder) {
        this.id = id;
        this.name = name;
        this.priceDeltaCents = priceDeltaCents;
        this.available = available;
        this.sortOrder = sortOrder;
    }
}
