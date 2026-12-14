package com.bethanysbakery.admin.feature.menus;

/** Maps operational filters and actions to server-owned order states. */
public final class OrderStateMapping {
    public enum Filter {
        ALL, TO_PREP, READY, PICKED_UP
    }

    private OrderStateMapping() {
    }

    public static boolean matchesFilter(String status, Filter filter) {
        if (status == null || filter == null) return false;
        switch (filter) {
            case ALL:
                return true;
            case TO_PREP:
                return "PENDING".equals(status) || "ACCEPTED".equals(status);
            case READY:
                return "READY".equals(status);
            case PICKED_UP:
                return "COMPLETED".equals(status);
            default:
                return false;
        }
    }

    public static boolean canAccept(String status) {
        return "PENDING".equals(status);
    }

    public static boolean canReject(String status) {
        return "PENDING".equals(status);
    }

    public static boolean canMarkReady(String status) {
        return "ACCEPTED".equals(status);
    }

    public static boolean canMarkCompleted(String status) {
        return "READY".equals(status);
    }

    public static boolean canCancel(String status) {
        return "PENDING".equals(status) || "ACCEPTED".equals(status) || "READY".equals(status);
    }

    public static boolean canNotifyDelay(String status) {
        return "PENDING".equals(status) || "ACCEPTED".equals(status) || "READY".equals(status);
    }
}
