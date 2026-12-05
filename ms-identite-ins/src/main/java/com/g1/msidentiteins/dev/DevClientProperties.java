package com.g1.msidentiteins.dev;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Frontend OAuth2 client seeded by {@link DevRegisteredClientSeeder} ({@code identity.dev-client.*}):
 * local defaults in application-dev.yml, required {@code DEV_CLIENT_*} variables when a deployed
 * instance runs with {@code SEED_CLIENTS=true}.
 */
@Validated
@ConfigurationProperties("identity.dev-client")
public record DevClientProperties(
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotBlank String redirectUri,
        @NotNull Duration accessTokenTtl) {
}
