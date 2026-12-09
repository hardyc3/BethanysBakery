package com.bethanysbakery.admin.feature.menus;

import com.bethanysbakery.admin.feature.catalog.CustomizationGroup;
import com.bethanysbakery.admin.feature.catalog.CustomizationOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Maps template defaults and offering snapshots into editable request values. */
public final class OfferingCustomizationMapper {
    private OfferingCustomizationMapper() {
    }

    public static List<OfferingOptionGroupWrite> fromTemplate(List<CustomizationGroup> groups) {
        List<OfferingOptionGroupWrite> result = new ArrayList<>();
        if (groups == null) return result;
        for (CustomizationGroup group : groups) {
            List<OfferingOptionWrite> options = new ArrayList<>();
            for (CustomizationOption option : group.options) {
                options.add(new OfferingOptionWrite(option.id, option.name,
                        option.priceDeltaCents, option.available, option.sortOrder));
            }
            result.add(new OfferingOptionGroupWrite(group.id, group.name, group.selectionType,
                    group.required, group.minSelections, group.maxSelections, group.sortOrder,
                    options));
        }
        return result;
    }

    public static List<OfferingOptionGroupWrite> fromOffering(
            List<OfferingOptionGroup> groups) {
        List<OfferingOptionGroupWrite> result = new ArrayList<>();
        if (groups == null) return result;
        for (OfferingOptionGroup group : groups) {
            List<OfferingOptionWrite> options = new ArrayList<>();
            List<OfferingOption> sourceOptions = group.options == null
                    ? Collections.emptyList() : group.options;
            for (OfferingOption option : sourceOptions) {
                options.add(new OfferingOptionWrite(option.id, option.name,
                        option.priceDeltaCents, option.available, option.sortOrder));
            }
            result.add(new OfferingOptionGroupWrite(group.id, group.name, group.selectionType,
                    group.required, group.minSelections, group.maxSelections, group.sortOrder,
                    options));
        }
        return result;
    }
}
