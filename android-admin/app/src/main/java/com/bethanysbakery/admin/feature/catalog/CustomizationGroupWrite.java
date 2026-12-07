package com.bethanysbakery.admin.feature.catalog;

import java.util.Collections;
import java.util.List;

public final class CustomizationGroupWrite {
    public final String id;
    public final String name;
    public final String selectionType;
    public final boolean required;
    public final int minSelections;
    public final int maxSelections;
    public final int sortOrder;
    public final List<CustomizationOptionWrite> options;

    public CustomizationGroupWrite(String id, String name, String selectionType, boolean required,
                                   int minSelections, int maxSelections, int sortOrder,
                                   List<CustomizationOptionWrite> options) {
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
