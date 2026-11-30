package com.g1.msidentiteins.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Authorization server settings ({@code identity.*}).
 *
 * @param issuer   exact value of the {@code iss} claim; must match what resource servers validate
 * @param audience value written into the {@code aud} claim of access tokens
 * @param jwt      signing key configuration
 */
@Validated
@ConfigurationProperties("identity")
public record IdentityProperties(
        @NotBlank String issuer,
        @NotBlank String audience,
        @Valid @NotNull Jwt jwt) {

    /**
     * @param keystorePath      Spring resource location of a PKCS12 keystore ({@code file:...} or {@code classpath:...})
     * @param keystorePassword  keystore (and key) password
     * @param keyAlias          alias of the key entry; empty = the single private-key entry
     * @param keyId             {@code kid} published in the JWK Set; empty = RFC 7638 thumbprint
     * @param allowGeneratedKey dev only: generate an ephemeral key when no keystore is configured
     */
    public record Jwt(
            String keystorePath,
            String keystorePassword,
            String keyAlias,
            String keyId,
            @DefaultValue("false") boolean allowGeneratedKey) {
    }
}
