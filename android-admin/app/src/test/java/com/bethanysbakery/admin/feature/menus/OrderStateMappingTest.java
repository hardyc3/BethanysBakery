package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OrderStateMappingTest {

    @Test
    void toPrepIncludesPendingAndAcceptedOnly() {
        assertEquals(true, OrderStateMapping.matchesFilter("PENDING", OrderStateMapping.Filter.TO_PREP));
        assertEquals(true, OrderStateMapping.matchesFilter("ACCEPTED", OrderStateMapping.Filter.TO_PREP));
        assertEquals(false, OrderStateMapping.matchesFilter("READY", OrderStateMapping.Filter.TO_PREP));
        assertEquals(false, OrderStateMapping.matchesFilter("COMPLETED", OrderStateMapping.Filter.TO_PREP));
    }

    @Test
    void readyAndPickedUpMapToServerStates() {
        assertEquals(true, OrderStateMapping.matchesFilter("READY", OrderStateMapping.Filter.READY));
        assertEquals(false, OrderStateMapping.matchesFilter("PENDING", OrderStateMapping.Filter.READY));
        assertEquals(true, OrderStateMapping.matchesFilter("COMPLETED", OrderStateMapping.Filter.PICKED_UP));
        assertEquals(true, OrderStateMapping.canMarkReady("ACCEPTED"));
        assertEquals(false, OrderStateMapping.canMarkReady("PENDING"));
        assertEquals(true, OrderStateMapping.canMarkCompleted("READY"));
        assertEquals(false, OrderStateMapping.canMarkCompleted("ACCEPTED"));
    }

    @Test
    void unknownStatesNeverMatchOperationalFilters() {
        assertEquals(false, OrderStateMapping.matchesFilter(null, OrderStateMapping.Filter.TO_PREP));
        assertEquals(false, OrderStateMapping.matchesFilter("OTHER", OrderStateMapping.Filter.READY));
    }

    @Test
    void actionAvailabilityMatchesSupportedServerTransitions() {
        assertEquals(true, OrderStateMapping.canAccept("PENDING"));
        assertEquals(false, OrderStateMapping.canAccept("ACCEPTED"));
        assertEquals(true, OrderStateMapping.canReject("PENDING"));
        assertEquals(false, OrderStateMapping.canReject("READY"));
        assertEquals(true, OrderStateMapping.canCancel("READY"));
        assertEquals(false, OrderStateMapping.canCancel("COMPLETED"));
        assertEquals(true, OrderStateMapping.canNotifyDelay("ACCEPTED"));
        assertEquals(false, OrderStateMapping.canNotifyDelay("COMPLETED"));
    }
}
