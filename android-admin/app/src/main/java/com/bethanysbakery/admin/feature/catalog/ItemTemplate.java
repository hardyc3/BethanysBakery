package com.bethanysbakery.admin.feature.catalog;

import com.bethanysbakery.admin.feature.menus.Media;

import java.util.Collections;
import java.util.List;

public final class ItemTemplate {
    public final String id;
    public final String name;
    public final String description;
    public final Media photo;
    public final String ingredientsText;
    public final List<String> allergenTags;
    public final boolean active;
    public final List<CustomizationGroup> customizationGroups;
    public final int version;
    public final String createdAt;
    public final String updatedAt;

    public ItemTemplate(String id, String name, String description, Media photo,
                        String ingredientsText, List<String> allergenTags, boolean active,
                        List<CustomizationGroup> customizationGroups, int version,
                        String createdAt, String updatedAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.photo = photo;
        this.ingredientsText = ingredientsText;
        this.allergenTags = allergenTags == null ? Collections.emptyList() : allergenTags;
        this.active = active;
        this.customizationGroups = customizationGroups == null
                ? Collections.emptyList() : customizationGroups;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
