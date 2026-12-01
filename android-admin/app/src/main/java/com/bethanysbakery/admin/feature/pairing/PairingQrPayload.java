package com.bethanysbakery.admin.feature.pairing;

import com.google.gson.annotations.SerializedName;

public final class PairingQrPayload {
    @SerializedName("v")
    public int v;
    @SerializedName("pairUrl")
    public String pairUrl;
    @SerializedName("apiUrl")
    public String apiUrl;
    @SerializedName("code")
    public String code;
}
