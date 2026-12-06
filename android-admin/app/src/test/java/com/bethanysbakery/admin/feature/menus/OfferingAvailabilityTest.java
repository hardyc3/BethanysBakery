package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

/** Unit tests for offering reserved/remaining and sold-out display logic. */
class OfferingAvailabilityTest {

    private Offering offering(Integer limit, Integer reserved, Integer available) {
        return new Offering("id", "date", "template", "Sourdough", null, null, null,
                Collections.emptyList(), 650, limit, reserved, available, null, "ACTIVE",
                Collections.emptyList(), Collections.emptyList(), 1);
    }

    @Test
    void availableQuantityUsesServerValue() {
        assertEquals(4, offering(24, 18, 4).availableQuantity());
        assertEquals(24, offering(24, 0, 24).availableQuantity());
    }

    @Test
    void soldOutStateUsesServerAvailability() {
        assertFalse(offering(10, 18, 1).isSoldOut());
        assertTrue(offering(10, 18, 0).isSoldOut());
    }

    @Test
    void soldOutWhenNoAvailability() {
        assertTrue(offering(24, 24, 0).isSoldOut());
        assertFalse(offering(24, 23, 1).isSoldOut());
    }

    @Test
    void nullServerAvailabilityDefaultsToUnavailable() {
        assertEquals(0, offering(null, 0, null).availableQuantity());
        assertTrue(offering(null, 0, null).isSoldOut());
    }
}
