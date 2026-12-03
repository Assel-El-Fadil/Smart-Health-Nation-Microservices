package com.g1.msidentiteins.dev;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Dev-only back-office client ({@code identity.dev-backoffice-client.*}, defined in application-dev.yml):
 * a machine client ({@code client_credentials}) holding the account-management scope.
 */
@Validated
@ConfigurationProperties("identity.dev-backoffice-client")
public record DevBackofficeClientProperties(
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotNull Duration accessTokenTtl) {
}
