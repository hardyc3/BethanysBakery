package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

public final class AdminDeviceSummary {
    @SerializedName("id")
    public String id;
    @SerializedName("name")
    public String name;
    @SerializedName("platform")
    public String platform;
    @SerializedName("status")
    public String status;
    @SerializedName("pairedAt")
    public String pairedAt;
    @SerializedName("lastSeenAt")
    public String lastSeenAt;
    @SerializedName("revokedAt")
    public String revokedAt;
    @SerializedName("appVersion")
    public String appVersion;
}
