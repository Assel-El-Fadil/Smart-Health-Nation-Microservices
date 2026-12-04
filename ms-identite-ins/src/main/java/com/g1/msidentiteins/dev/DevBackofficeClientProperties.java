package com.g1.msidentiteins.dev;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Back-office machine client ({@code client_credentials}, account-management scope) seeded by
 * {@link DevRegisteredClientSeeder} ({@code identity.dev-backoffice-client.*}): local defaults in
 * application-dev.yml, required {@code DEV_BACKOFFICE_CLIENT_*} variables with {@code SEED_CLIENTS=true}.
 */
@Validated
@ConfigurationProperties("identity.dev-backoffice-client")
public record DevBackofficeClientProperties(
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotNull Duration accessTokenTtl) {
}
