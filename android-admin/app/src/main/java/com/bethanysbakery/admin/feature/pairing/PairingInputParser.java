package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import okhttp3.HttpUrl;

public final class PairingInputParser {
    private static final Gson GSON = new Gson();
    private static final int MAX_PAYLOAD_LENGTH = 4096;
    private static final int MAX_CODE_LENGTH = 256;
    private static final Set<String> ALLOWED_QR_FIELDS =
            new HashSet<>(Arrays.asList("v", "pairUrl", "apiUrl", "code"));

    private PairingInputParser() { }

    public static PairingInputResult parseQr(String payload, AdminBuildConfig config) {
        if (payload == null || payload.length() > MAX_PAYLOAD_LENGTH) {
            return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
        }
        try {
            JsonElement element = JsonParser.parseString(payload);
            if (!element.isJsonObject()) {
                return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
            }
            JsonObject object = element.getAsJsonObject();
            if (!object.keySet().equals(ALLOWED_QR_FIELDS)) {
                return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
            }
            if (!object.get("v").isJsonPrimitive() || !object.get("v").getAsJsonPrimitive().isNumber()
                    || !object.get("pairUrl").isJsonPrimitive() || !object.get("pairUrl").getAsJsonPrimitive().isString()
                    || !object.get("apiUrl").isJsonPrimitive() || !object.get("apiUrl").getAsJsonPrimitive().isString()
                    || !object.get("code").isJsonPrimitive() || !object.get("code").getAsJsonPrimitive().isString()) {
                return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
            }
            PairingQrPayload qr = GSON.fromJson(object, PairingQrPayload.class);
            if (qr == null || qr.pairUrl == null || qr.apiUrl == null || qr.code == null) {
                return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
            }
            return parse(qr.v, qr.pairUrl, qr.apiUrl, qr.code, config);
        } catch (RuntimeException e) {
            return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
        }
    }

    public static PairingInputResult parseManual(String pairUrl, String apiUrl, String code,
                                                 AdminBuildConfig config) {
        if (pairUrl == null || apiUrl == null || code == null
                || pairUrl.length() > MAX_PAYLOAD_LENGTH || apiUrl.length() > MAX_PAYLOAD_LENGTH) {
            return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
        }
        return parse(1, pairUrl, apiUrl, code, config);
    }

    private static PairingInputResult parse(int version, String pairUrl, String apiUrl, String code,
                                            AdminBuildConfig config) {
        if (version != 1) return new PairingInputResult.Invalid(PairingInputError.UNSUPPORTED_VERSION);
        if (code.trim().isEmpty()) return new PairingInputResult.Invalid(PairingInputError.BLANK_CODE);
        if (code.length() > MAX_CODE_LENGTH) {
            return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
        }
        if (!PairingUrlValidator.isValid(pairUrl, PairingUrlValidator.Endpoint.PAIR, config)) {
            return new PairingInputResult.Invalid(PairingInputError.INVALID_PAIR_URL);
        }
        if (!PairingUrlValidator.isValid(apiUrl, PairingUrlValidator.Endpoint.API, config)) {
            return new PairingInputResult.Invalid(PairingInputError.INVALID_API_URL);
        }
        HttpUrl validatedPair = HttpUrl.parse(pairUrl);
        HttpUrl validatedApi = HttpUrl.parse(apiUrl);
        if (validatedPair == null || validatedApi == null) {
            return new PairingInputResult.Invalid(PairingInputError.MALFORMED_INPUT);
        }
        return new PairingInputResult.Valid(new PairingInput(validatedPair, validatedApi, code.trim()));
    }
}
