package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to preview notification recipients (docs/api/openapi.yaml NotificationRecipientPreviewRequest). */
public final class NotificationRecipientPreviewRequest {
    @SerializedName("eventType")
    public final String eventType;
    @SerializedName("entityType")
    public final String entityType;
    @SerializedName("entityId")
    public final String entityId;

    public NotificationRecipientPreviewRequest(String eventType, String entityType, String entityId) {
        this.eventType = eventType;
        this.entityType = entityType;
        this.entityId = entityId;
    }
}
