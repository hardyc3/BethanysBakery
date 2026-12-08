package com.bethanysbakery.admin.feature.catalog;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ItemTemplateValidator {
    private ItemTemplateValidator() {}

    public static boolean isValid(ItemTemplateWrite write) {
        return validationErrors(write).isEmpty();
    }

    public static List<String> validationErrors(ItemTemplateWrite write) {
        List<String> errors = new ArrayList<>();
        if (write == null) {
            errors.add("Template is required");
            return errors;
        }
        if (write.name == null || write.name.trim().isEmpty()) {
            errors.add("Name is required");
        } else if (write.name.length() > 120) {
            errors.add("Name must be at most 120 characters");
        }
        if (write.description != null && write.description.length() > 2000) {
            errors.add("Description must be at most 2000 characters");
        }
        if (write.ingredientsText != null && write.ingredientsText.length() > 4000) {
            errors.add("Ingredients must be at most 4000 characters");
        }

        Set<String> allergens = normalizeAllergens(write.allergenTags);
        if (allergens.size() > 20) {
            errors.add("At most 20 allergen tags are allowed");
        }
        if (write.allergenTags != null) {
            for (String tag : write.allergenTags) {
                if (tag != null && tag.trim().length() > 60) {
                    errors.add("Allergen tags must be at most 60 characters");
                    break;
                }
            }
        }

        if (write.customizationGroups.size() > 20) {
            errors.add("At most 20 customization groups are allowed");
        }
        for (CustomizationGroupWrite group : write.customizationGroups) {
            if (group == null) continue;
            String label = group.name == null || group.name.trim().isEmpty()
                    ? "Customization group" : group.name.trim();
            if (group.name == null || group.name.trim().isEmpty()) {
                errors.add("Customization group name is required");
            } else if (group.name.trim().length() > 80) {
                errors.add("Customization group names must be at most 80 characters");
            }
            if (!"SINGLE".equalsIgnoreCase(group.selectionType)
                    && !"MULTI".equalsIgnoreCase(group.selectionType)) {
                errors.add(label + " has invalid selection type");
            }
            if (group.options.isEmpty()) {
                errors.add(label + " must have at least one option");
            }
            if (group.options.size() > 50) {
                errors.add(label + " must have at most 50 options");
            }
            if ("SINGLE".equalsIgnoreCase(group.selectionType) && group.maxSelections > 1) {
                errors.add(label + " is single-select; max selections must be 1");
            }
            if ("SINGLE".equalsIgnoreCase(group.selectionType)) {
                if (group.required && group.minSelections != 1) {
                    errors.add(label + " is required; required single-select min selections must be 1");
                }
                if (!group.required && group.minSelections != 0) {
                    errors.add(label + " is optional; optional single-select min selections must be 0");
                }
            }
            if (group.minSelections > group.maxSelections) {
                errors.add(label + " has min selections greater than max selections");
            }
            if (group.minSelections < 0 || group.maxSelections < 1) {
                errors.add(label + " has invalid selection bounds");
            }

            Set<String> names = new HashSet<>();
            boolean duplicate = false;
            for (CustomizationOptionWrite option : group.options) {
                if (option == null) continue;
                if (option.name == null || option.name.trim().isEmpty()) {
                    errors.add(label + " has an option name is required");
                } else if (option.name.trim().length() > 80) {
                    errors.add(label + " has an option name longer than 80 characters");
                }
                if (option.name != null
                        && !names.add(option.name.trim().toLowerCase(Locale.ROOT))) {
                    duplicate = true;
                }
                if (option.priceDeltaCents < 0) {
                    errors.add(label + " has a negative price delta");
                }
            }
            if (duplicate) {
                errors.add(label + " has duplicate option names");
            }
        }
        return errors;
    }

    public static Set<String> normalizeAllergens(List<String> tags) {
        Set<String> normalized = new LinkedHashSet<>();
        if (tags == null) return normalized;
        for (String tag : tags) {
            if (tag == null) continue;
            String value = tag.trim();
            if (!value.isEmpty()) {
                normalized.add(value.toLowerCase(Locale.ROOT));
            }
        }
        return normalized;
    }
}
