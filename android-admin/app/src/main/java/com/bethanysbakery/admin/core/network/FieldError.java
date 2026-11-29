package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

public final class FieldError {
    @SerializedName("field")
    public final String field;
    @SerializedName("message")
    public final String message;

    public FieldError(String field, String message) {
        this.field = field;
        this.message = message;
    }
}
