package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/** Per-channel breakdown of notified customers (docs/api/openapi.yaml RecipientChannelCounts). */
public final class RecipientChannelCounts implements Serializable {
    @SerializedName("email")
    public final Integer email;
    @SerializedName("sms")
    public final Integer sms;

    public RecipientChannelCounts(Integer email, Integer sms) {
        this.email = email == null ? 0 : email;
        this.sms = sms == null ? 0 : sms;
    }
}
