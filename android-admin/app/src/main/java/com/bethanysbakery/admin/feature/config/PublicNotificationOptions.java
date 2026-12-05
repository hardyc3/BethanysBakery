package com.bethanysbakery.admin.feature.config;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Server-owned notification choices (docs/api/openapi.yaml PublicNotificationOptions). */
public final class PublicNotificationOptions {
    @SerializedName("events")
    public final List<NotificationEventOption> events;
    @SerializedName("noneSelectedMessage")
    public final String noneSelectedMessage;

    public PublicNotificationOptions(List<NotificationEventOption> events,
                                     String noneSelectedMessage) {
        this.events = events;
        this.noneSelectedMessage = noneSelectedMessage;
    }
}
