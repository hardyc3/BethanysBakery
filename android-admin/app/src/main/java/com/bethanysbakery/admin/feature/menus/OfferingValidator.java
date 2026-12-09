package com.bethanysbakery.admin.feature.menus;

import java.util.ArrayList;
import java.util.List;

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
        return errors;
    }

    public static boolean isValid(OfferingWrite offering) {
        return validationErrors(offering).isEmpty();
    }
}
