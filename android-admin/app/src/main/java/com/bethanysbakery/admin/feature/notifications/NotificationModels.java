package com.bethanysbakery.admin.feature.notifications;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/** DTOs for the server-owned admin notification queue (docs/api/openapi.yaml Notification). */
public final class NotificationModels {
    private NotificationModels() {
    }

    public static final class NotificationItem implements Serializable {
        @SerializedName("id") public String id;
        @SerializedName("recipientType") public String recipientType;
        @SerializedName("eventType") public String eventType;
        @SerializedName("entityType") public String entityType;
        @SerializedName("entityId") public String entityId;
        @SerializedName("status") public String status;
        @SerializedName("createdAt") public String createdAt;
        @SerializedName("scheduledAt") public String scheduledAt;
        @SerializedName("sentAt") public String sentAt;
        @SerializedName("attempts") public int attempts;
        @SerializedName("lastError") public String lastError;
        @SerializedName("deliveries")
        public List<NotificationDelivery> deliveries = Collections.emptyList();
    }

    public static final class NotificationDelivery implements Serializable {
        @SerializedName("channel") public String channel;
        @SerializedName("destinationMasked") public String destinationMasked;
        @SerializedName("status") public String status;
        @SerializedName("providerMessageId") public String providerMessageId;
        @SerializedName("attempts") public int attempts;
        @SerializedName("lastError") public String lastError;
        @SerializedName("sentAt") public String sentAt;
    }

    public static final class NotificationList {
        @SerializedName("items") public List<NotificationItem> items = Collections.emptyList();
        @SerializedName("total") public long total;
    }
}
