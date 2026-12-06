package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** A bake date within a menu, with pickup windows and offerings (docs/api/openapi.yaml MenuDate). */
public final class MenuDate {
    @SerializedName("id")
    public final String id;
    @SerializedName("menuId")
    public final String menuId;
    @SerializedName("bakeDate")
    public final String bakeDate;
    @SerializedName("status")
    public final String status;
    @SerializedName("reminderSentAt")
    public final String reminderSentAt;
    @SerializedName("cancelledAt")
    public final String cancelledAt;
    @SerializedName("cancellationReason")
    public final String cancellationReason;
    @SerializedName("pickupWindows")
    public final List<PickupWindow> pickupWindows;
    @SerializedName("offerings")
    public final List<Offering> offerings;
    @SerializedName("version")
    public final Integer version;

    public MenuDate(String id, String menuId, String bakeDate, String status,
                    String reminderSentAt, String cancelledAt, String cancellationReason,
                    List<PickupWindow> pickupWindows, List<Offering> offerings, Integer version) {
        this.id = id;
        this.menuId = menuId;
        this.bakeDate = bakeDate;
        this.status = status;
        this.reminderSentAt = reminderSentAt;
        this.cancelledAt = cancelledAt;
        this.cancellationReason = cancellationReason;
        this.pickupWindows = pickupWindows == null ? java.util.Collections.emptyList() : pickupWindows;
        this.offerings = offerings == null ? java.util.Collections.emptyList() : offerings;
        this.version = version;
    }

    public boolean isDraft() {
        return "DRAFT".equals(status);
    }

    public boolean isPublished() {
        return "PUBLISHED".equals(status);
    }

    public boolean isCancelled() {
        return "CANCELLED".equals(status);
    }
}
