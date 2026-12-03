package com.bethanysbakery.api.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** Fails fast if the local profile is activated alongside a production profile.
 * The local profile logs OTP codes to console (LocalOtpSender) and must never
 * run in production or staging. */
@Component
@Profile("local")
public class LocalProfileGuard {

    private final Environment environment;

    public LocalProfileGuard(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        if (environment.acceptsProfiles(Profiles.of("prod", "staging"))) {
            throw new IllegalStateException("local profile must never be combined with prod or staging");
        }
    }
}
