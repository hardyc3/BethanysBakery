package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Full menu with dates, windows, and offerings (docs/api/openapi.yaml Menu). */
public final class Menu {
    @SerializedName("id")
    public final String id;
    @SerializedName("title")
    public final String title;
    @SerializedName("notes")
    public final String notes;
    @SerializedName("status")
    public final MenuStatus status;
    @SerializedName("notificationEnabled")
    public final Boolean notificationEnabled;
    @SerializedName("notifyAt")
    public final String notifyAt;
    @SerializedName("notifySentAt")
    public final String notifySentAt;
    @SerializedName("publishedAt")
    public final String publishedAt;
    @SerializedName("cancelledAt")
    public final String cancelledAt;
    @SerializedName("cancellationReason")
    public final String cancellationReason;
    @SerializedName("dates")
    public final List<MenuDate> dates;
    @SerializedName("version")
    public final Integer version;
    @SerializedName("createdAt")
    public final String createdAt;
    @SerializedName("updatedAt")
    public final String updatedAt;

    public Menu(String id, String title, String notes, MenuStatus status,
                Boolean notificationEnabled, String notifyAt, String notifySentAt,
                String publishedAt, String cancelledAt, String cancellationReason,
                List<MenuDate> dates, Integer version, String createdAt, String updatedAt) {
        this.id = id;
        this.title = title;
        this.notes = notes;
        this.status = status;
        this.notificationEnabled = notificationEnabled;
        this.notifyAt = notifyAt;
        this.notifySentAt = notifySentAt;
        this.publishedAt = publishedAt;
        this.cancelledAt = cancelledAt;
        this.cancellationReason = cancellationReason;
        this.dates = dates == null ? java.util.Collections.emptyList() : dates;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public boolean isPublished() {
        return status == MenuStatus.PUBLISHED;
    }

    public boolean isDraft() {
        return status == MenuStatus.DRAFT;
    }

    public boolean isCancelled() {
        return status == MenuStatus.CANCELLED;
    }
}
