package com.bethanysbakery.admin.core.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class AdminBuildConfigTest {

    private static AdminBuildConfig config(List<String> pins, boolean pinningEnabled, boolean isDebug) {
        return new AdminBuildConfig(
                "https://bakery.cherry-home.com/admin/v1/devices/pair",
                "https://bakery.cherry-home.com/admin/v1",
                pins,
                pinningEnabled,
                isDebug,
                Collections.emptyList(),
                "1.0.0");
    }

    private static AdminBuildConfig config() {
        return config(Arrays.asList("sha256/primary", "sha256/backup"), true, false);
    }

    @Test
    void releaseAcceptsTwoPinsWithPinningEnabled() {
        assertDoesNotThrow(() -> config());
    }

    @Test
    void releaseRejectsDisabledPinning() {
        assertThrows(IllegalArgumentException.class,
                () -> config(Arrays.asList("sha256/primary", "sha256/backup"), false, false));
    }

    @Test
    void releaseRejectsFewerThanTwoPins() {
        assertThrows(IllegalArgumentException.class,
                () -> config(Collections.singletonList("sha256/primary"), true, false));
    }

    @Test
    void debugMayDisablePinning() {
        assertDoesNotThrow(() -> config(Collections.emptyList(), false, true));
    }
}
