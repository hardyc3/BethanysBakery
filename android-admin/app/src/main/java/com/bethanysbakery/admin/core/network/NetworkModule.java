package com.bethanysbakery.admin.core.network;

import com.bethanysbakery.admin.core.config.AdminBuildConfig;
import com.bethanysbakery.admin.core.storage.TokenStore;
import com.bethanysbakery.admin.feature.pairing.PairingRepository;
import com.bethanysbakery.admin.feature.pairing.RetrofitPairingRepository;

import com.google.gson.Gson;

import java.util.concurrent.Executors;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class NetworkModule {

    @Provides
    @Singleton
    static Gson provideGson() {
        return new Gson();
    }

    @Provides
    @Singleton
    static AdminHttpClientFactory provideHttpClientFactory() {
        return new AdminHttpClientFactory();
    }

    @Provides
    @Singleton
    static AdminApi provideAdminApi(AuthenticatedApiProvider provider) {
        return provider.adminApi();
    }

    @Provides
    @Singleton
    static PairingRepository providePairingRepository(AdminBuildConfig config,
                                                      AdminHttpClientFactory factory,
                                                      Gson gson) {
        return new RetrofitPairingRepository(config, factory, gson);
    }

    @Provides
    @Singleton
    static java.util.concurrent.Executor provideExecutor() {
        return Executors.newSingleThreadExecutor();
    }
}
