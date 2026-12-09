package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

class OfferingValidatorTest {
    @Test
    void validOfferingPassesAtBoundaryValues() {
        OfferingWrite offering = new OfferingWrite("template", null, null, null, null,
                Collections.emptyList(), 99999, 9999, 9999,
                Collections.singletonList("window"), Collections.emptyList());

        assertTrue(OfferingValidator.isValid(offering));
    }

    @Test
    void invalidMoneyQuantityCustomerLimitAndWindowAssignmentFail() {
        OfferingWrite offering = new OfferingWrite(null, null, null, null, null,
                Collections.emptyList(), -1, 0, 2,
                Collections.emptyList(), Collections.emptyList());

        assertFalse(OfferingValidator.isValid(offering));
    }

    @Test
    void maxPerCustomerCannotExceedQuantityLimit() {
        OfferingWrite offering = new OfferingWrite("template", null, null, null, null,
                Collections.emptyList(), 500, 2, 9999,
                Collections.singletonList("window"), Collections.emptyList());

        assertFalse(OfferingValidator.isValid(offering));
    }

    @Test
    void customizationOverridesMustRespectSelectionAndPriceRules() {
        OfferingOptionGroupWrite group = new OfferingOptionGroupWrite(
                null, "Toppings", "SINGLE", true, 0, 2, 0,
                Arrays.asList(
                        new OfferingOptionWrite(null, "Caramel", -1, true, 0),
                        new OfferingOptionWrite(null, "Walnut", 25, true, 1)));
        OfferingWrite offering = new OfferingWrite("template", null, null, null, null,
                Collections.emptyList(), 500, 2, null,
                Collections.singletonList("window"), Collections.singletonList(group));

        assertFalse(OfferingValidator.isValid(offering));
    }
}
