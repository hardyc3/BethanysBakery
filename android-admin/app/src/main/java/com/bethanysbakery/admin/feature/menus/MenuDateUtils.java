package com.bethanysbakery.admin.feature.menus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Time helpers for the bakery domain. All bake dates are interpreted in America/Denver per the
 * domain model; instants are serialized as ISO-8601 UTC strings for the API.
 */
public final class MenuDateUtils {
    private static final ZoneId DENVER = ZoneId.of("America/Denver");

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter UTC_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private MenuDateUtils() {
    }

    public static ZoneId denver() {
        return DENVER;
    }

    /** Format a bake date for the API (YYYY-MM-DD, Denver calendar date). */
    public static String bakeDate(LocalDate date) {
        return DATE_FMT.format(date);
    }

    /** Local date of "now" in Denver. */
    public static LocalDate nowDenver() {
        return LocalDate.now(DENVER);
    }

    /**
     * Combine a Denver bake date with a local time into an ISO-8601 UTC instant string.
     * Used for pickup window startAt / endAt / orderCutoffAt.
     */
    public static String toUtcInstant(LocalDate date, LocalTime time) {
        ZonedDateTime zoned = LocalDateTime.of(date, time).atZone(DENVER);
        return zoned.toInstant().toString();
    }

    /** Server cutoff rule: pickup start minus 12 hours in the America/Denver domain. */
    public static String orderCutoffAt(String pickupStartAt) {
        if (pickupStartAt == null) return null;
        try {
            return ZonedDateTime.parse(pickupStartAt).toInstant()
                    .minus(12, ChronoUnit.HOURS).toString();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Server default new-menu notification: first bake date minus four days at 09:00 Denver,
     * returned as an ISO-8601 UTC instant string.
     */
    public static String defaultNotifyAt(LocalDate firstBakeDate) {
        if (firstBakeDate == null) return null;
        return firstBakeDate.minusDays(4).atTime(LocalTime.of(9, 0))
                .atZone(DENVER).toInstant().toString();
    }

    /** Format an API instant as a readable America/Denver date and time with zone label. */
    public static String formatDenverDateTime(String utcInstant) {
        if (utcInstant == null || utcInstant.isEmpty()) return "";
        try {
            LocalDateTime local = toDenverLocal(utcInstant);
            return local.format(DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a"))
                    + " MT";
        } catch (DateTimeParseException e) {
            return utcInstant;
        }
    }

    /** ISO-8601 UTC instant string -> LocalDateTime in Denver. */
    public static LocalDateTime toDenverLocal(String utcInstant) {
        if (utcInstant == null) return null;
        return ZonedDateTime.parse(utcInstant).withZoneSameInstant(DENVER).toLocalDateTime();
    }

    /** Start of a Denver bake date as a UTC instant string (D 00:00 Denver). */
    public static String startOfDay(LocalDate date) {
        return toUtcInstant(date, LocalTime.MIDNIGHT);
    }

    /** End of a Denver bake date as a UTC instant string (D 23:59:59 Denver). */
    public static String endOfDay(LocalDate date) {
        return toUtcInstant(date, LocalTime.of(23, 59, 59));
    }

    /**
     * Derive pickup windows by slicing [pickupStarts, pickupEnds] into equal slots of
     * slotLengthMinutes. Each window gets maxOrders = ordersPerSlot. All inputs are Denver local
     * times on bakeDate; output instants are UTC.
     */
    public static List<PickupWindowWrite> deriveWindows(LocalDate bakeDate,
                                                        LocalTime pickupStarts,
                                                        LocalTime pickupEnds,
                                                        int slotLengthMinutes,
                                                        int ordersPerSlot) {
        List<PickupWindowWrite> windows = new ArrayList<>();
        if (pickupStarts == null || pickupEnds == null
                || !pickupEnds.isAfter(pickupStarts)
                || slotLengthMinutes <= 0 || ordersPerSlot <= 0) {
            return windows;
        }
        LocalTime cursor = pickupStarts;
        while (cursor.isBefore(pickupEnds)) {
            LocalTime slotEnd = cursor.plusMinutes(slotLengthMinutes);
            if (slotEnd.isAfter(pickupEnds)) {
                slotEnd = pickupEnds;
            }
            String label = slotLabel(cursor, slotEnd);
            windows.add(new PickupWindowWrite(
                    label,
                    toUtcInstant(bakeDate, cursor),
                    toUtcInstant(bakeDate, slotEnd),
                    ordersPerSlot));
            cursor = slotEnd;
            if (cursor.equals(pickupEnds)) break;
        }
        return windows;
    }

    /** Parse a YYYY-MM-DD bake date; returns null when blank or unparseable. */
    public static LocalDate parseLocalDate(String bakeDate) {
        if (bakeDate == null || bakeDate.isEmpty()) return null;
        try {
            return LocalDate.parse(bakeDate);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String slotLabel(LocalTime start, LocalTime end) {
        return start.format(DateTimeFormatter.ofPattern("h:mm a")) + " - "
                + end.format(DateTimeFormatter.ofPattern("h:mm a"));
    }

    /** Human-readable week label, e.g. "NOVEMBER 16-22", spanning the 7 days from start. */
    public static String weekLabel(LocalDate start) {
        LocalDate end = start.plusDays(6);
        return start.getMonth().name() + " " + start.getDayOfMonth()
                + "\u2013" + end.getDayOfMonth();
    }

    /** "Fri, Nov 20" style day chip label. */
    public static String dayChipLabel(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEE, MMM d"));
    }

    /** "Friday, Nov 20" style full day label. */
    public static String dayFullLabel(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEEE, MMM d"));
    }

    /** Difference in whole minutes between two local times. */
    public static long minutesBetween(LocalTime start, LocalTime end) {
        return ChronoUnit.MINUTES.between(start, end);
    }
}
