package com.bethanysbakery.admin.feature.catalog;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AllergenSuggestions {
    private static final List<String> VALUES = Collections.unmodifiableList(Arrays.asList(
            "milk", "eggs", "wheat", "soy", "peanuts", "tree nuts", "fish", "shellfish", "sesame"));

    private AllergenSuggestions() {}

    public static List<String> values() {
        return VALUES;
    }
}
