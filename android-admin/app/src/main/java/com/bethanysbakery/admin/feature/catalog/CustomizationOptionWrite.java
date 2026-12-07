package com.bethanysbakery.admin.feature.catalog;

public final class CustomizationOptionWrite {
    public final String id;
    public final String name;
    public final int priceDeltaCents;
    public final boolean available;
    public final int sortOrder;

    public CustomizationOptionWrite(String id, String name, int priceDeltaCents,
                                    boolean available, int sortOrder) {
        this.id = id;
        this.name = name;
        this.priceDeltaCents = priceDeltaCents;
        this.available = available;
        this.sortOrder = sortOrder;
    }
}
