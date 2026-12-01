package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;

import okhttp3.HttpUrl;

/** Exact endpoint allowlist. Nothing here performs a network call. */
public final class PairingUrlValidator {
    public enum Endpoint { PAIR, API }

    private PairingUrlValidator() { }

    public static boolean isValid(String value, Endpoint endpoint, AdminBuildConfig config) {
        HttpUrl expected = HttpUrl.parse(endpoint == Endpoint.PAIR ? config.getPairUrl() : config.getAdminApiUrl());
        HttpUrl candidate = HttpUrl.parse(value);
        if (expected == null || candidate == null) return false;
        if (hasText(candidate.username()) || hasText(candidate.password())
                || hasText(candidate.fragment())) return false;
        if (hasText(candidate.query())) return false;
        if (!candidate.pathSegments().equals(expected.pathSegments())) return false;

        if ("http".equals(candidate.scheme()) && config.isDebug()) {
            return "10.0.2.2".equals(candidate.host()) || config.getDebugLanHosts().contains(candidate.host());
        }
        return "https".equals(candidate.scheme()) && candidate.port() == 443 && candidate.equals(expected);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isEmpty();
    }
}
