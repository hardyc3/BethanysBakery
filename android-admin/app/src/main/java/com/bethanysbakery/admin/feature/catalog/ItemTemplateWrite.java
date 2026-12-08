package com.bethanysbakery.admin.feature.catalog;

import java.util.Collections;
import java.util.List;

public final class ItemTemplateWrite {
    public final String name;
    public final String description;
    public final String photoMediaId;
    public final String ingredientsText;
    public final List<String> allergenTags;
    public final boolean active;
    public final List<CustomizationGroupWrite> customizationGroups;

    public ItemTemplateWrite(String name, String description, String photoMediaId,
                             String ingredientsText, List<String> allergenTags, boolean active,
                             List<CustomizationGroupWrite> customizationGroups) {
        this.name = name;
        this.description = description;
        this.photoMediaId = photoMediaId;
        this.ingredientsText = ingredientsText;
        this.allergenTags = allergenTags == null ? Collections.emptyList() : allergenTags;
        this.active = active;
        this.customizationGroups = customizationGroups == null
                ? Collections.emptyList() : customizationGroups;
    }
}
