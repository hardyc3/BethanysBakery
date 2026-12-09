package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Request to create or update an offering (docs/api/openapi.yaml OfferingWrite). */
public final class OfferingWrite {
    @SerializedName("itemTemplateId")
    public final String itemTemplateId;
    @SerializedName("name")
    public final String name;
    @SerializedName("description")
    public final String description;
    @SerializedName("photoMediaId")
    public final String photoMediaId;
    @SerializedName("ingredientsText")
    public final String ingredientsText;
    @SerializedName("allergenTags")
    public final List<String> allergenTags;
    @SerializedName("priceCents")
    public final Integer priceCents;
    @SerializedName("quantityLimit")
    public final Integer quantityLimit;
    @SerializedName("maxPerCustomer")
    public final Integer maxPerCustomer;
    @SerializedName("windowIds")
    public final List<String> windowIds;
    @SerializedName("customizationGroups")
    public final List<OfferingOptionGroupWrite> customizationGroups;

    public OfferingWrite(String itemTemplateId, String name, String description,
                         String photoMediaId, String ingredientsText, List<String> allergenTags,
                         Integer priceCents, Integer quantityLimit, Integer maxPerCustomer,
                         List<String> windowIds,
                         List<OfferingOptionGroupWrite> customizationGroups) {
        this.itemTemplateId = itemTemplateId;
        this.name = name;
        this.description = description;
        this.photoMediaId = photoMediaId;
        this.ingredientsText = ingredientsText;
        this.allergenTags = allergenTags;
        this.priceCents = priceCents;
        this.quantityLimit = quantityLimit;
        this.maxPerCustomer = maxPerCustomer;
        this.windowIds = windowIds;
        this.customizationGroups = customizationGroups;
    }
}
