package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to cancel a menu (docs/api/openapi.yaml CancelMenuRequest). */
public final class CancelMenuRequest {
    @SerializedName("reason")
    public final String reason;

    public CancelMenuRequest(String reason) {
        this.reason = reason;
    }
}
