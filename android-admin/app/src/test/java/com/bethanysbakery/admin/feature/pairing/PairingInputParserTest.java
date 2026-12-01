package com.bethanysbakery.admin.feature.pairing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class PairingInputParserTest {

    private static final String PAIR_URL = "https://bakery.cherry-home.com/admin/v1/devices/pair";
    private static final String API_URL = "https://bakery.cherry-home.com/admin/v1";

    private static AdminBuildConfig config(boolean isDebug, boolean pinningEnabled, List<String> debugLanHosts) {
        return new AdminBuildConfig(
                PAIR_URL,
                API_URL,
                Arrays.asList("primary", "backup"),
                pinningEnabled,
                isDebug,
                debugLanHosts,
                "1.0.0");
    }

    private static String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }

    private final AdminBuildConfig releaseConfig = config(false, true, Collections.emptyList());
    private final AdminBuildConfig debugConfig =
            config(true, false, Collections.singletonList("192.168.1.42"));

    @Test
    void acceptsV1QrWithExactConfiguredEndpoints() {
        String json = "{\"v\":1,"
                + "\"pairUrl\":\"https://bakery.cherry-home.com/admin/v1/devices/pair\","
                + "\"apiUrl\":\"https://bakery.cherry-home.com/admin/v1\","
                + "\"code\":\"one-time-code\"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertTrue(result instanceof PairingInputResult.Valid);
        PairingInputResult.Valid valid = (PairingInputResult.Valid) result;
        assertEquals(releaseConfig.getPairUrl(), valid.getInput().getPairUrl().toString());
        assertEquals(releaseConfig.getAdminApiUrl(), valid.getInput().getApiUrl().toString());
        assertEquals("one-time-code", valid.getInput().getCode());
    }

    @Test
    void rejectsMalformedQrJsonWithoutProducingInput() {
        PairingInputResult result = PairingInputParser.parseQr("{\"v\":1,\"pairUrl\":\"https://", releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT), result);
    }

    @Test
    void rejectsUnknownQrVersion() {
        String json = "{\"v\":2,"
                + "\"pairUrl\":\"https://bakery.cherry-home.com/admin/v1/devices/pair\","
                + "\"apiUrl\":\"https://bakery.cherry-home.com/admin/v1\","
                + "\"code\":\"code\"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.UNSUPPORTED_VERSION), result);
    }

    @Test
    void rejectsQrMissingRequiredFields() {
        String json = "{\"v\":1,\"pairUrl\":\"https://bakery.cherry-home.com/admin/v1/devices/pair\"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT), result);
    }

    @Test
    void rejectsQrWhosePairHostIsNotOnAllowlist() {
        String json = "{\"v\":1,"
                + "\"pairUrl\":\"https://evil.example.com/admin/v1/devices/pair\","
                + "\"apiUrl\":\"https://bakery.cherry-home.com/admin/v1\","
                + "\"code\":\"code\"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), result);
    }

    @Test
    void rejectsQrWhoseApiPathIsNotOnAllowlist() {
        String json = "{\"v\":1,"
                + "\"pairUrl\":\"https://bakery.cherry-home.com/admin/v1/devices/pair\","
                + "\"apiUrl\":\"https://bakery.cherry-home.com/api/v1\","
                + "\"code\":\"code\"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_API_URL), result);
    }

    @Test
    void rejectsBlankPairingCode() {
        String json = "{\"v\":1,"
                + "\"pairUrl\":\"https://bakery.cherry-home.com/admin/v1/devices/pair\","
                + "\"apiUrl\":\"https://bakery.cherry-home.com/admin/v1\","
                + "\"code\":\"   \"}";

        PairingInputResult result = PairingInputParser.parseQr(json, releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.BLANK_CODE), result);
    }

    @Test
    void rejectsHttpPairingUrlInRelease() {
        PairingInputResult result = PairingInputParser.parseManual(
                "http://bakery.cherry-home.com/admin/v1/devices/pair", API_URL, "code", releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), result);
    }

    @Test
    void rejectsNonDefaultPortInRelease() {
        PairingInputResult result = PairingInputParser.parseManual(
                "https://bakery.cherry-home.com:8443/admin/v1/devices/pair", API_URL, "code", releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), result);
    }

    @Test
    void rejectsUserinfoAndFragments() {
        PairingInputResult withUserInfo = PairingInputParser.parseManual(
                "https://user@bakery.cherry-home.com/admin/v1/devices/pair", API_URL, "code", releaseConfig);
        PairingInputResult withFragment = PairingInputParser.parseManual(
                "https://bakery.cherry-home.com/admin/v1/devices/pair#frag", API_URL, "code", releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), withUserInfo);
        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), withFragment);
    }

    @Test
    void debugAcceptsEmulatorLoopbackAndDocumentedLanHostOverHttp() {
        PairingInputResult emulator = PairingInputParser.parseManual(
                "http://10.0.2.2:8080/admin/v1/devices/pair",
                "http://10.0.2.2:8080/admin/v1",
                "code",
                debugConfig);
        PairingInputResult lan = PairingInputParser.parseManual(
                "http://192.168.1.42:8080/admin/v1/devices/pair",
                "http://192.168.1.42:8080/admin/v1",
                "code",
                debugConfig);

        assertTrue(emulator instanceof PairingInputResult.Valid);
        assertTrue(lan instanceof PairingInputResult.Valid);
    }

    @Test
    void debugStillRejectsOtherHttpHostsAndWrongPaths() {
        PairingInputResult otherHost = PairingInputParser.parseManual(
                "http://evil.example.com:8080/admin/v1/devices/pair",
                "http://10.0.2.2:8080/admin/v1",
                "code",
                debugConfig);
        PairingInputResult wrongPath = PairingInputParser.parseManual(
                "http://10.0.2.2:8080/pair",
                "http://10.0.2.2:8080/admin/v1",
                "code",
                debugConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), otherHost);
        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL), wrongPath);
    }

    @Test
    void acceptsManualEntryWithValidEndpoints() {
        PairingInputResult result = PairingInputParser.parseManual(
                releaseConfig.getPairUrl(), releaseConfig.getAdminApiUrl(), "manual-code", releaseConfig);

        assertTrue(result instanceof PairingInputResult.Valid);
        assertEquals("manual-code", ((PairingInputResult.Valid) result).getInput().getCode());
    }

    @Test
    void rejectsApiUrlHostQueryStringAndNonDefaultPort() {
        PairingInputResult wrongHost = PairingInputParser.parseManual(
                PAIR_URL, "https://evil.example.com/admin/v1", "code", releaseConfig);
        PairingInputResult query = PairingInputParser.parseManual(
                PAIR_URL, "https://bakery.cherry-home.com/admin/v1?code=code", "code", releaseConfig);
        PairingInputResult port = PairingInputParser.parseManual(
                PAIR_URL, "https://bakery.cherry-home.com:8443/admin/v1", "code", releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_API_URL), wrongHost);
        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_API_URL), query);
        assertEquals(new PairingInputResult.Invalid(PairingInputError.INVALID_API_URL), port);
    }

    @Test
    void rejectsOversizedQrPayloadAndPairingCode() {
        String hugeQr = "{\"code\":\"" + repeat('a', 5000) + "\"}";
        PairingInputResult hugeCode = PairingInputParser.parseManual(
                releaseConfig.getPairUrl(), releaseConfig.getAdminApiUrl(), repeat('a', 257), releaseConfig);

        assertEquals(new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT),
                PairingInputParser.parseQr(hugeQr, releaseConfig));
        assertEquals(new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT), hugeCode);
    }
}
