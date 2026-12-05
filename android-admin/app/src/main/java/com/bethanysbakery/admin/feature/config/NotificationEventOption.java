package com.bethanysbakery.admin.feature.config;

import com.google.gson.annotations.SerializedName;

/** Per-event channel availability reported to the client (docs/api/openapi.yaml NotificationEventOption). */
public final class NotificationEventOption {
    @SerializedName("eventType")
    public final String eventType;
    @SerializedName("emailAvailable")
    public final Boolean emailAvailable;
    @SerializedName("smsAvailable")
    public final Boolean smsAvailable;

    public NotificationEventOption(String eventType, Boolean emailAvailable,
                                   Boolean smsAvailable) {
        this.eventType = eventType;
        this.emailAvailable = emailAvailable;
        this.smsAvailable = smsAvailable;
    }
}
