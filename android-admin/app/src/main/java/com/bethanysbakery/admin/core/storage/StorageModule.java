package com.bethanysbakery.admin.core.storage;

import android.content.Context;

import com.bethanysbakery.admin.core.security.DeviceKeyManager;
import com.bethanysbakery.admin.core.security.EncryptedFileStore;
import com.bethanysbakery.admin.core.storage.EncryptedTokenStore;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class StorageModule {

    @Provides
    @Singleton
    static EncryptedFileStore provideSecrets(@ApplicationContext Context context) {
        return new EncryptedFileStore(context);
    }

    @Provides
    @Singleton
    static DeviceKeyManager provideDeviceKeys(EncryptedFileStore secrets) {
        return new DeviceKeyManager(secrets);
    }

    @Provides
    @Singleton
    static PairedDeviceStore providePairedDeviceStore(@ApplicationContext Context context,
                                                      EncryptedFileStore secrets) {
        return new PairedDeviceStore(context, secrets);
    }

    @Provides
    @Singleton
    static TokenStore provideTokenStore(EncryptedFileStore secrets) {
        return new EncryptedTokenStore(secrets);
    }
}
