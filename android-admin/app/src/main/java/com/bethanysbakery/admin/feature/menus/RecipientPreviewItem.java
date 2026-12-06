package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;

/** One masked recipient in a preview (docs/api/openapi.yaml RecipientPreviewItem). */
public final class RecipientPreviewItem implements Serializable {
    @SerializedName("customerId")
    public final String customerId;
    @SerializedName("name")
    public final String name;
    @SerializedName("channels")
    public final List<String> channels;
    @SerializedName("emailMasked")
    public final String emailMasked;
    @SerializedName("phoneMasked")
    public final String phoneMasked;
    @SerializedName("reasons")
    public final List<String> reasons;

    public RecipientPreviewItem(String customerId, String name, List<String> channels,
                                String emailMasked, String phoneMasked, List<String> reasons) {
        this.customerId = customerId;
        this.name = name;
        this.channels = channels == null ? java.util.Collections.emptyList() : channels;
        this.emailMasked = emailMasked;
        this.phoneMasked = phoneMasked;
        this.reasons = reasons == null ? java.util.Collections.emptyList() : reasons;
    }
}
