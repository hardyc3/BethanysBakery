package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request fields for an offering customization option. */
public final class OfferingOptionWrite {
    @SerializedName("id")
    public final String id;
    @SerializedName("name")
    public final String name;
    @SerializedName("priceDeltaCents")
    public final Integer priceDeltaCents;
    @SerializedName("available")
    public final Boolean available;
    @SerializedName("sortOrder")
    public final Integer sortOrder;

    public OfferingOptionWrite(String id, String name, Integer priceDeltaCents,
                               Boolean available, Integer sortOrder) {
        this.id = id;
        this.name = name;
        this.priceDeltaCents = priceDeltaCents;
        this.available = available;
        this.sortOrder = sortOrder;
    }
}
