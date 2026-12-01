package com.bethanysbakery.admin.core.network;

import javax.inject.Inject;
import javax.inject.Singleton;

/** In-memory mirror for the synchronous OkHttp interceptor; encrypted source of truth is storage. */
@Singleton
public final class DeviceApiKeyProvider {
    private volatile String apiKey;

    @Inject
    public DeviceApiKeyProvider() { }

    public String getApiKey() { return apiKey; }

    public void set(String value) { apiKey = value; }

    public void clear() { apiKey = null; }
}
