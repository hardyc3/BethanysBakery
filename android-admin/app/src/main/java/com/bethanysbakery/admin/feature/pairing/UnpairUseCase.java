package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.network.DeviceApiKeyProvider;
import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.storage.PairedDeviceStore;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class UnpairUseCase {
    private final PairedDeviceStore store;
    private final DeviceKeyManager keys;
    private final DeviceApiKeyProvider apiKey;

    @Inject
    public UnpairUseCase(PairedDeviceStore store, DeviceKeyManager keys, DeviceApiKeyProvider apiKey) {
        this.store = store;
        this.keys = keys;
        this.apiKey = apiKey;
    }

    public void invoke() {
        try {
            store.clear();
        } finally {
            try {
                keys.delete();
            } finally {
                // A failed file delete must never leave a usable identity behind.
                apiKey.clear();
            }
        }
    }
}
