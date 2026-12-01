package com.bethanysbakery.admin.core.config;

import com.bethanysbakery.admin.BuildConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class ConfigModule {

    @Provides
    @Singleton
    static AdminBuildConfig provideConfig() {
        return new AdminBuildConfig(
                BuildConfig.APP_PAIR_URL,
                BuildConfig.APP_ADMIN_API_URL,
                split(BuildConfig.ADMIN_API_PINS),
                BuildConfig.PINNING_ENABLED,
                BuildConfig.DEBUG,
                split(BuildConfig.DEBUG_LAN_HOSTS),
                BuildConfig.VERSION_NAME,
                BuildConfig.DEBUG ? BuildConfig.TEST_CA_PEM : ""
        );
    }

    private static List<String> split(String value) {
        if (value == null || value.trim().isEmpty()) return Collections.emptyList();
        List<String> values = new ArrayList<>();
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) values.add(trimmed);
        }
        return Collections.unmodifiableList(values);
    }
}
