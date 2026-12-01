package com.bethanysbakery.admin.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Build-time endpoint and TLS policy. Values are injected from Gradle; the app cannot edit them.
 */
public final class AdminBuildConfig {
    private final String pairUrl;
    private final String adminApiUrl;
    private final List<String> pins;
    private final boolean pinningEnabled;
    private final boolean debug;
    private final List<String> debugLanHosts;
    private final String appVersion;
    private final String testCaPem;

    public AdminBuildConfig(String pairUrl, String adminApiUrl, List<String> pins,
                            boolean pinningEnabled, boolean debug, List<String> debugLanHosts,
                            String appVersion, String testCaPem) {
        if (!debug && (!pinningEnabled || pins.size() < 2)) {
            throw new IllegalArgumentException(
                    "Release builds need pinning enabled with a primary and a backup SPKI SHA-256 pin");
        }
        this.pairUrl = pairUrl;
        this.adminApiUrl = adminApiUrl;
        this.pins = Collections.unmodifiableList(new ArrayList<>(pins));
        this.pinningEnabled = pinningEnabled;
        this.debug = debug;
        this.debugLanHosts = Collections.unmodifiableList(new ArrayList<>(debugLanHosts));
        this.appVersion = appVersion;
        this.testCaPem = testCaPem == null ? "" : testCaPem;
    }

    public AdminBuildConfig(String pairUrl, String adminApiUrl, List<String> pins,
                            boolean pinningEnabled, boolean debug, List<String> debugLanHosts,
                            String appVersion) {
        this(pairUrl, adminApiUrl, pins, pinningEnabled, debug, debugLanHosts, appVersion, "");
    }

    public String getPairUrl() { return pairUrl; }
    public String getAdminApiUrl() { return adminApiUrl; }
    public List<String> getPins() { return pins; }
    public boolean isPinningEnabled() { return pinningEnabled; }
    public boolean isDebug() { return debug; }
    public List<String> getDebugLanHosts() { return debugLanHosts; }
    public String getAppVersion() { return appVersion; }
    public String getTestCaPem() { return testCaPem; }
}
