package com.bethanysbakery.admin.feature.menus;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/** DTOs for the server-owned admin orders, summary, and bake-list contracts. */
public final class OrderModels {
    private OrderModels() {
    }

    public static final class AdminOrder implements Serializable {
        @SerializedName("id") public String id;
        @SerializedName("orderNumber") public String orderNumber;
        @SerializedName("status") public String status;
        @SerializedName("paymentStatus") public String paymentStatus;
        @SerializedName("paymentMethod") public String paymentMethod;
        @SerializedName("menuDateId") public String menuDateId;
        @SerializedName("bakeDate") public String bakeDate;
        @SerializedName("pickupWindow") public PickupWindowRef pickupWindow;
        @SerializedName("customer") public OrderCustomer customer;
        @SerializedName("lines") public List<OrderLine> lines;
        @SerializedName("subtotalCents") public int subtotalCents;
        @SerializedName("totalCents") public int totalCents;
        @SerializedName("notes") public String notes;
        @SerializedName("rejectionReason") public String rejectionReason;
        @SerializedName("cancellationReason") public String cancellationReason;
        @SerializedName("cancelledBy") public String cancelledBy;
        @SerializedName("acceptedAt") public String acceptedAt;
        @SerializedName("readyAt") public String readyAt;
        @SerializedName("completedAt") public String completedAt;
        @SerializedName("paidAt") public String paidAt;
        @SerializedName("delayNotifiedAt") public String delayNotifiedAt;
        @SerializedName("delayReason") public String delayReason;
        @SerializedName("expiresAt") public String expiresAt;
        @SerializedName("createdAt") public String createdAt;
        @SerializedName("updatedAt") public String updatedAt;
        @SerializedName("paymentInstructions") public PaymentInstructions paymentInstructions;
    }

    public static final class OrderList {
        @SerializedName("items") public List<AdminOrder> items = Collections.emptyList();
        @SerializedName("total") public long total;
    }

    public static final class PickupWindowRef implements Serializable {
        @SerializedName("id") public String id;
        @SerializedName("label") public String label;
        @SerializedName("startAt") public String startAt;
        @SerializedName("endAt") public String endAt;
    }

    public static final class OrderCustomer implements Serializable {
        @SerializedName("name") public String name;
        @SerializedName("email") public String email;
        @SerializedName("phone") public String phone;
    }

    public static final class OrderLine implements Serializable {
        @SerializedName("id") public String id;
        @SerializedName("offeringId") public String offeringId;
        @SerializedName("itemName") public String itemName;
        @SerializedName("unitPriceCents") public int unitPriceCents;
        @SerializedName("quantity") public int quantity;
        @SerializedName("lineTotalCents") public int lineTotalCents;
        @SerializedName("options") public List<OrderLineOption> options = Collections.emptyList();
        @SerializedName("notes") public String notes;
    }

    public static final class OrderLineOption implements Serializable {
        @SerializedName("groupName") public String groupName;
        @SerializedName("optionName") public String optionName;
        @SerializedName("priceDeltaCents") public int priceDeltaCents;
    }

    public static final class PaymentInstructions implements Serializable {
        @SerializedName("venmoHandle") public String venmoHandle;
        @SerializedName("venmoDisplayName") public String venmoDisplayName;
        @SerializedName("amountCents") public int amountCents;
        @SerializedName("note") public String note;
        @SerializedName("venmoDeepLink") public String venmoDeepLink;
    }

    public static final class AdminSummary {
        @SerializedName("bakeDate") public String bakeDate;
        @SerializedName("pending") public long pending;
        @SerializedName("accepted") public long accepted;
        @SerializedName("ready") public long ready;
        @SerializedName("completed") public long completed;
        @SerializedName("unpaid") public long unpaid;
    }

    public static final class BakeList {
        @SerializedName("bakeDate") public String bakeDate;
        @SerializedName("generatedAt") public String generatedAt;
        @SerializedName("orderCount") public long orderCount;
        @SerializedName("items") public List<BakeListItem> items = Collections.emptyList();
    }

    public static final class BakeListItem {
        @SerializedName("offeringId") public String offeringId;
        @SerializedName("itemName") public String itemName;
        @SerializedName("totalQuantity") public int totalQuantity;
        @SerializedName("options") public List<BakeListOptionCount> options = Collections.emptyList();
    }

    public static final class BakeListOptionCount {
        @SerializedName("groupName") public String groupName;
        @SerializedName("optionName") public String optionName;
        @SerializedName("count") public int count;
    }

    public static final class ReasonRequest {
        @SerializedName("reason") public final String reason;

        public ReasonRequest(String reason) {
            this.reason = reason;
        }
    }

    public static final class PaymentUpdateRequest {
        @SerializedName("paid") public final boolean paid;
        @SerializedName("method") public final String method;

        public PaymentUpdateRequest(boolean paid, String method) {
            this.paid = paid;
            this.method = method;
        }
    }

    public static final class DelayRequest {
        @SerializedName("reason") public final String reason;

        public DelayRequest(String reason) {
            this.reason = reason;
        }
    }
}
