package com.bethanysbakery.admin.feature.config;

import com.google.gson.annotations.SerializedName;

/** Public bakery configuration (docs/api/openapi.yaml PublicConfig). Fetched once from /api/v1/config. */
public final class PublicConfig {
    @SerializedName("bakeryName")
    public final String bakeryName;
    @SerializedName("timezone")
    public final String timezone;
    @SerializedName("pickupAddress")
    public final String pickupAddress;
    @SerializedName("mapsUrl")
    public final String mapsUrl;
    @SerializedName("supportEmail")
    public final String supportEmail;
    @SerializedName("orderCutoffHours")
    public final Integer orderCutoffHours;
    @SerializedName("notificationOptions")
    public final PublicNotificationOptions notificationOptions;

    public PublicConfig(String bakeryName, String timezone, String pickupAddress,
                        String mapsUrl, String supportEmail, Integer orderCutoffHours,
                        PublicNotificationOptions notificationOptions) {
        this.bakeryName = bakeryName;
        this.timezone = timezone;
        this.pickupAddress = pickupAddress;
        this.mapsUrl = mapsUrl;
        this.supportEmail = supportEmail;
        this.orderCutoffHours = orderCutoffHours;
        this.notificationOptions = notificationOptions;
    }
}
