package com.bethanysbakery.admin.feature.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

/** Unit tests for Denver timezone-aware date/time helpers. */
class MenuDateUtilsTest {

    @Test
    void weekLabelSpansSevenDays() {
        assertEquals("NOVEMBER 16\u201322", MenuDateUtils.weekLabel(LocalDate.of(2026, 11, 16)));
        assertEquals("DECEMBER 28\u20133", MenuDateUtils.weekLabel(LocalDate.of(2026, 12, 28)));
    }

    @Test
    void dayChipLabelFormat() {
        assertEquals("Fri, Nov 20", MenuDateUtils.dayChipLabel(LocalDate.of(2026, 11, 20)));
        assertEquals("Sun, Nov 22", MenuDateUtils.dayChipLabel(LocalDate.of(2026, 11, 22)));
    }

    @Test
    void toUtcInstantRoundtripsThroughDenver() {
        LocalDate date = LocalDate.of(2026, 11, 20);
        LocalTime time = LocalTime.of(9, 0);
        String instant = MenuDateUtils.toUtcInstant(date, time);
        // Denver is UTC-7 in November (MST), so 09:00 Denver = 16:00 UTC (Instant is always Z).
        assertEquals("2026-11-20T16:00:00Z", instant);
        assertEquals(LocalTime.of(9, 0), MenuDateUtils.toDenverLocal(instant).toLocalTime());
        assertEquals(date, MenuDateUtils.toDenverLocal(instant).toLocalDate());
    }

    @Test
    void deriveWindowsSlicesIntoSlots() {
        LocalDate date = LocalDate.of(2026, 11, 20);
        java.util.List<PickupWindowWrite> windows = MenuDateUtils.deriveWindows(
                date, LocalTime.of(9, 0), LocalTime.of(12, 0), 30, 6);
        assertEquals(6, windows.size());
        assertEquals("9:00 AM - 9:30 AM", windows.get(0).label);
        assertEquals(6, windows.get(0).maxOrders);
        // Last slot ends exactly at pickupEnds.
        assertEquals("11:30 AM - 12:00 PM", windows.get(5).label);
    }

    @Test
    void deriveWindowsRejectsInvalidRange() {
        LocalDate date = LocalDate.of(2026, 11, 20);
        assertTrue(MenuDateUtils.deriveWindows(
                date, LocalTime.of(12, 0), LocalTime.of(9, 0), 30, 6).isEmpty());
        assertTrue(MenuDateUtils.deriveWindows(
                date, LocalTime.of(9, 0), LocalTime.of(12, 0), 0, 6).isEmpty());
    }

    @Test
    void orderCutoffIsTwelveHoursBeforePickupStart() {
        assertEquals("2026-11-20T04:00:00Z",
                MenuDateUtils.orderCutoffAt("2026-11-20T16:00:00Z"));
    }

    @Test
    void orderCutoffSubtractsDomainHoursAcrossDstStart() {
        assertEquals("2026-03-07T21:00:00Z",
                MenuDateUtils.orderCutoffAt("2026-03-08T09:00:00Z"));
    }

    @Test
    void orderCutoffReturnsNullForInvalidInstant() {
        assertEquals(null, MenuDateUtils.orderCutoffAt("not-an-instant"));
    }

    @Test
    void defaultNotifyAtIsFourDaysBeforeFirstBakeAtNineDenver() {
        assertEquals("2026-11-16T16:00:00Z",
                MenuDateUtils.defaultNotifyAt(LocalDate.of(2026, 11, 20)));
        assertEquals("2026-07-16T15:00:00Z",
                MenuDateUtils.defaultNotifyAt(LocalDate.of(2026, 7, 20)));
        assertEquals(null, MenuDateUtils.defaultNotifyAt(null));
    }

    @Test
    void defaultNotifyAtHandlesDstBoundaryBakeDate() {
        // 2026-03-08 is the US DST start; four days earlier is still MST.
        assertEquals("2026-03-04T16:00:00Z",
                MenuDateUtils.defaultNotifyAt(LocalDate.of(2026, 3, 8)));
    }

    @Test
    void formatDenverDateTimeLabelsMountainTime() {
        assertEquals("Nov 16, 2026 9:00 AM MT",
                MenuDateUtils.formatDenverDateTime("2026-11-16T16:00:00Z"));
        assertEquals("Jul 16, 2026 9:00 AM MT",
                MenuDateUtils.formatDenverDateTime("2026-07-16T15:00:00Z"));
        assertEquals("not-an-instant",
                MenuDateUtils.formatDenverDateTime("not-an-instant"));
    }
}
