package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** An item template offered on a bake date (docs/api/openapi.yaml Offering). */
public final class Offering {
    @SerializedName("id")
    public final String id;
    @SerializedName("menuDateId")
    public final String menuDateId;
    @SerializedName("itemTemplateId")
    public final String itemTemplateId;
    @SerializedName("name")
    public final String name;
    @SerializedName("description")
    public final String description;
    @SerializedName("photo")
    public final Media photo;
    @SerializedName("ingredientsText")
    public final String ingredientsText;
    @SerializedName("allergenTags")
    public final List<String> allergenTags;
    @SerializedName("priceCents")
    public final Integer priceCents;
    @SerializedName("quantityLimit")
    public final Integer quantityLimit;
    @SerializedName("reservedCount")
    public final Integer reservedCount;
    @SerializedName("availableQuantity")
    public final Integer availableQuantity;
    @SerializedName("maxPerCustomer")
    public final Integer maxPerCustomer;
    @SerializedName("status")
    public final String status;
    @SerializedName("windowIds")
    public final List<String> windowIds;
    @SerializedName("customizationGroups")
    public final List<Object> customizationGroups;
    @SerializedName("version")
    public final Integer version;

    public Offering(String id, String menuDateId, String itemTemplateId, String name,
                    String description, Media photo, String ingredientsText,
                    List<String> allergenTags, Integer priceCents, Integer quantityLimit,
                    Integer reservedCount, Integer availableQuantity, Integer maxPerCustomer,
                    String status, List<String> windowIds, List<Object> customizationGroups,
                    Integer version) {
        this.id = id;
        this.menuDateId = menuDateId;
        this.itemTemplateId = itemTemplateId;
        this.name = name;
        this.description = description;
        this.photo = photo;
        this.ingredientsText = ingredientsText;
        this.allergenTags = allergenTags == null ? java.util.Collections.emptyList() : allergenTags;
        this.priceCents = priceCents;
        this.quantityLimit = quantityLimit;
        this.reservedCount = reservedCount == null ? 0 : reservedCount;
        this.availableQuantity = availableQuantity;
        this.maxPerCustomer = maxPerCustomer;
        this.status = status;
        this.windowIds = windowIds == null ? java.util.Collections.emptyList() : windowIds;
        this.customizationGroups = customizationGroups == null
                ? java.util.Collections.emptyList() : customizationGroups;
        this.version = version;
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    /** Available quantity per the domain invariant: max(0, quantityLimit - reservedCount). */
    public int availableQuantity() {
        if (quantityLimit == null) return 0;
        int remaining = quantityLimit - (reservedCount == null ? 0 : reservedCount);
        return remaining < 0 ? 0 : remaining;
    }

    public boolean isSoldOut() {
        return availableQuantity() <= 0;
    }
}
