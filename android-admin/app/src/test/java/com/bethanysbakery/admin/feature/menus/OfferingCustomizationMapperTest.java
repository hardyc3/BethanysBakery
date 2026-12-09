package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bethanysbakery.admin.feature.catalog.CustomizationGroup;
import com.bethanysbakery.admin.feature.catalog.CustomizationOption;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class OfferingCustomizationMapperTest {

    @Test
    void mapsTemplateSnapshotToEditableOverrides() {
        CustomizationGroup templateGroup = new CustomizationGroup("group-1", "Add-ons",
                "MULTI", false, 0, 2, 3,
                Collections.singletonList(new CustomizationOption(
                        "option-1", "Caramel", 75, true, 4)));

        List<OfferingOptionGroupWrite> writes =
                OfferingCustomizationMapper.fromTemplate(
                        Collections.singletonList(templateGroup));

        assertEquals(1, writes.size());
        assertEquals("group-1", writes.get(0).id);
        assertEquals("Add-ons", writes.get(0).name);
        assertEquals(3, writes.get(0).sortOrder);
        assertEquals("option-1", writes.get(0).options.get(0).id);
        assertEquals(75, writes.get(0).options.get(0).priceDeltaCents);
        assertEquals(4, writes.get(0).options.get(0).sortOrder);
    }

    @Test
    void mapsOfferingSnapshotWithoutLosingOverrideValues() {
        OfferingOptionGroup offeringGroup = new OfferingOptionGroup("snapshot-group",
                "Add-ons", "SINGLE", true, 1, 1, 0,
                Collections.singletonList(new OfferingOption(
                        "snapshot-option", "Caramel", 125, false, 0)));

        List<OfferingOptionGroupWrite> writes =
                OfferingCustomizationMapper.fromOffering(
                        Collections.singletonList(offeringGroup));

        assertEquals("snapshot-group", writes.get(0).id);
        assertEquals(true, writes.get(0).required);
        assertEquals(125, writes.get(0).options.get(0).priceDeltaCents);
        assertEquals(false, writes.get(0).options.get(0).available);
    }
}
