package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

/** Current admin profile returned by /admin/v1/me and embedded in AdminSession. */
public final class AdminProfile {
    @SerializedName("id")
    public final String id;
    @SerializedName("email")
    public final String email;
    @SerializedName("name")
    public final String name;

    public AdminProfile(String id, String email, String name) {
        this.id = id;
        this.email = email;
        this.name = name;
    }
}
