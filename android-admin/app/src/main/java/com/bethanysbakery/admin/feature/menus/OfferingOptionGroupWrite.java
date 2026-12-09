package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Request fields for an offering customization group. */
public final class OfferingOptionGroupWrite {
    @SerializedName("id")
    public final String id;
    @SerializedName("name")
    public final String name;
    @SerializedName("selectionType")
    public final String selectionType;
    @SerializedName("required")
    public final Boolean required;
    @SerializedName("minSelections")
    public final Integer minSelections;
    @SerializedName("maxSelections")
    public final Integer maxSelections;
    @SerializedName("sortOrder")
    public final Integer sortOrder;
    @SerializedName("options")
    public final List<OfferingOptionWrite> options;

    public OfferingOptionGroupWrite(String id, String name, String selectionType,
                                    Boolean required, Integer minSelections,
                                    Integer maxSelections, Integer sortOrder,
                                    List<OfferingOptionWrite> options) {
        this.id = id;
        this.name = name;
        this.selectionType = selectionType;
        this.required = required;
        this.minSelections = minSelections;
        this.maxSelections = maxSelections;
        this.sortOrder = sortOrder;
        this.options = options;
    }
}
