package com.bethanysbakery.admin.feature.menus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Client-side offering validation; the server remains authoritative. */
public final class OfferingValidator {
    private OfferingValidator() {
    }

    public static List<String> validationErrors(OfferingWrite offering) {
        List<String> errors = new ArrayList<>();
        if (offering == null) {
            errors.add("Offering is required.");
            return errors;
        }
        if (offering.itemTemplateId == null || offering.itemTemplateId.trim().isEmpty()) {
            errors.add("Item template is required.");
        }
        if (offering.priceCents == null || offering.priceCents < 0
                || offering.priceCents > 99999) {
            errors.add("Price must be between 0 and 99999 cents.");
        }
        if (offering.quantityLimit == null || offering.quantityLimit < 1
                || offering.quantityLimit > 9999) {
            errors.add("Bake limit must be between 1 and 9999.");
        }
        if (offering.maxPerCustomer != null
                && (offering.maxPerCustomer < 1 || offering.maxPerCustomer > 9999
                    || (offering.quantityLimit != null
                        && offering.maxPerCustomer > offering.quantityLimit))) {
            errors.add("Maximum per customer must be between 1 and the bake limit.");
        }
        if (offering.windowIds == null || offering.windowIds.isEmpty()) {
            errors.add("At least one pickup window is required.");
        }
        validateCustomizationGroups(offering.customizationGroups, errors);
        return errors;
    }

    private static void validateCustomizationGroups(List<OfferingOptionGroupWrite> groups,
                                                    List<String> errors) {
        if (groups == null) return;
        if (groups.size() > 20) errors.add("At most 20 customization groups are allowed.");
        Set<String> names = new HashSet<>();
        for (int groupIndex = 0; groupIndex < groups.size(); groupIndex++) {
            OfferingOptionGroupWrite group = groups.get(groupIndex);
            if (group == null) {
                errors.add("Customization groups cannot be empty.");
                continue;
            }
            String groupName = group.name == null ? "" : group.name.trim();
            if (groupName.isEmpty() || groupName.length() > 80) {
                errors.add("Customization group names must contain 1 to 80 characters.");
            }
            if (!names.add(groupName.toLowerCase(Locale.ROOT))) {
                errors.add("Customization group names must be unique.");
            }
            if (!"SINGLE".equals(group.selectionType) && !"MULTI".equals(group.selectionType)) {
                errors.add("Customization selection type must be SINGLE or MULTI.");
            }
            if (group.required == null || group.minSelections == null
                    || group.maxSelections == null || group.minSelections < 0
                    || group.maxSelections < 1 || group.minSelections > group.maxSelections) {
                errors.add("Customization selection limits are invalid.");
            } else if ("SINGLE".equals(group.selectionType) && group.maxSelections != 1) {
                errors.add("Single-selection groups must allow exactly one selection.");
            }
            if (group.options == null || group.options.isEmpty() || group.options.size() > 50) {
                errors.add("Each customization group needs 1 to 50 options.");
                continue;
            }
            Set<String> optionNames = new HashSet<>();
            for (OfferingOptionWrite option : group.options) {
                if (option == null) {
                    errors.add("Customization options cannot be empty.");
                    continue;
                }
                String optionName = option.name == null ? "" : option.name.trim();
                if (optionName.isEmpty() || optionName.length() > 80) {
                    errors.add("Customization option names must contain 1 to 80 characters.");
                }
                if (!optionNames.add(optionName.toLowerCase(Locale.ROOT))) {
                    errors.add("Customization option names must be unique within each group.");
                }
                if (option.priceDeltaCents == null || option.priceDeltaCents < 0) {
                    errors.add("Customization option prices cannot be negative.");
                }
            }
        }
    }

    public static boolean isValid(OfferingWrite offering) {
        return validationErrors(offering).isEmpty();
    }
}
