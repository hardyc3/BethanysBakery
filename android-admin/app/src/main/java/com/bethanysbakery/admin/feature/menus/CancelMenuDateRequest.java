package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

/** Request to cancel a bake date (docs/api/openapi.yaml CancelMenuDateRequest). */
public final class CancelMenuDateRequest {
    @SerializedName("reason")
    public final String reason;

    public CancelMenuDateRequest(String reason) {
        this.reason = reason;
    }
}
