package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;

/** Server-authoritative recipient preview for a notification event (docs/api/openapi.yaml NotificationRecipientPreview). */
public final class NotificationRecipientPreview implements Serializable {
    @SerializedName("eventType")
    public final String eventType;
    @SerializedName("asOf")
    public final String asOf;
    @SerializedName("customerCount")
    public final Integer customerCount;
    @SerializedName("channelCounts")
    public final RecipientChannelCounts channelCounts;
    @SerializedName("items")
    public final List<RecipientPreviewItem> items;
    @SerializedName("page")
    public final Integer page;
    @SerializedName("size")
    public final Integer size;
    @SerializedName("total")
    public final Integer total;

    public NotificationRecipientPreview(String eventType, String asOf, Integer customerCount,
                                        RecipientChannelCounts channelCounts,
                                        List<RecipientPreviewItem> items, Integer page,
                                        Integer size, Integer total) {
        this.eventType = eventType;
        this.asOf = asOf;
        this.customerCount = customerCount == null ? 0 : customerCount;
        this.channelCounts = channelCounts;
        this.items = items == null ? java.util.Collections.emptyList() : items;
        this.page = page;
        this.size = size;
        this.total = total;
    }
}
