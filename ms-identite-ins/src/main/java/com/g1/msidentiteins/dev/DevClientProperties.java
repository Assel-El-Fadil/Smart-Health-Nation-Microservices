package com.g1.msidentiteins.dev;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Dev-only registered client ({@code identity.dev-client.*}, defined in application-dev.yml).
 */
@Validated
@ConfigurationProperties("identity.dev-client")
public record DevClientProperties(
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotBlank String redirectUri,
        @NotNull Duration accessTokenTtl) {
}
