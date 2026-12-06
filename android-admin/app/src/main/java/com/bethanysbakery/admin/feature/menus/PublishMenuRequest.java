package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to publish a menu (docs/api/openapi.yaml PublishMenuRequest). */
public final class PublishMenuRequest {
    @SerializedName("notificationEnabled")
    public final Boolean notificationEnabled;
    @SerializedName("notifyAt")
    public final String notifyAt;

    public PublishMenuRequest(Boolean notificationEnabled, String notifyAt) {
        this.notificationEnabled = notificationEnabled;
        this.notifyAt = notifyAt;
    }
}
