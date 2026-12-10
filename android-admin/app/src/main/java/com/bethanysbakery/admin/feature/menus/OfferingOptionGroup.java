package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/** A customization group in an offering snapshot. */
public final class OfferingOptionGroup {
    @SerializedName("id")
    public final String id;
    @SerializedName("name")
    public final String name;
    @SerializedName("selectionType")
    public final String selectionType;
    @SerializedName("required")
    public final boolean required;
    @SerializedName("minSelections")
    public final int minSelections;
    @SerializedName("maxSelections")
    public final int maxSelections;
    @SerializedName("sortOrder")
    public final int sortOrder;
    @SerializedName("options")
    public final List<OfferingOption> options;

    public OfferingOptionGroup(String id, String name, String selectionType, boolean required,
                               int minSelections, int maxSelections, int sortOrder,
                               List<OfferingOption> options) {
        this.id = id;
        this.name = name;
        this.selectionType = selectionType;
        this.required = required;
        this.minSelections = minSelections;
        this.maxSelections = maxSelections;
        this.sortOrder = sortOrder;
        this.options = options == null ? Collections.emptyList() : options;
    }
}
