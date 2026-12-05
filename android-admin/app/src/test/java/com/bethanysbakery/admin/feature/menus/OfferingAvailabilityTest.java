package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

/** Unit tests for offering reserved/remaining and sold-out display logic. */
class OfferingAvailabilityTest {

    private Offering offering(Integer limit, Integer reserved) {
        return new Offering("id", "date", "template", "Sourdough", null, null, null,
                Collections.emptyList(), 650, limit, reserved, null, null, "ACTIVE",
                Collections.emptyList(), Collections.emptyList(), 1);
    }

    @Test
    void availableQuantityIsLimitMinusReserved() {
        assertEquals(6, offering(24, 18).availableQuantity());
        assertEquals(24, offering(24, 0).availableQuantity());
    }

    @Test
    void availableQuantityNeverNegativeWhenLimitLoweredBelowReserved() {
        assertEquals(0, offering(10, 18).availableQuantity());
        assertTrue(offering(10, 18).isSoldOut());
    }

    @Test
    void soldOutWhenNoAvailability() {
        assertTrue(offering(24, 24).isSoldOut());
        assertFalse(offering(24, 23).isSoldOut());
    }

    @Test
    void nullLimitMeansUnavailable() {
        assertEquals(0, offering(null, 0).availableQuantity());
        assertTrue(offering(null, 0).isSoldOut());
    }
}
