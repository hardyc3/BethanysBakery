package com.bethanysbakery.admin.core.network;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

public final class ProblemDetails {
    @SerializedName("type")
    public String type;
    @SerializedName("title")
    public String title;
    @SerializedName("status")
    public Integer status;
    @SerializedName("code")
    public String code;
    @SerializedName("detail")
    public String detail;
    @SerializedName("requestId")
    public String requestId;
    @SerializedName("errors")
    public List<FieldError> errors = Collections.emptyList();
}
