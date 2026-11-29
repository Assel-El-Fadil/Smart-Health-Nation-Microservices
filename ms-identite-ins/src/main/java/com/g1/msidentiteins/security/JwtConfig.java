package com.g1.msidentiteins.security;

import com.g1.msidentiteins.config.IdentityProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.Collection;

/**
 * Signing key ({@link JWKSource}, published at {@code /oauth2/jwks}) and the {@link JwtDecoder}
 * used by this service's own resource-server endpoints ({@code /api/**}, {@code /userinfo}).
 */
@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    @Bean
    JWKSource<SecurityContext> jwkSource(IdentityProperties properties, ResourceLoader resourceLoader) {
        // TODO(production): key rotation - publish the next key alongside the current one,
        //  switch signing to it, and remove the old key after the longest token lifetime.
        return new ImmutableJWKSet<>(new JWKSet(SigningKeys.resolve(properties.jwt(), resourceLoader)));
    }

    /**
     * Verifies tokens locally against the same key set (no HTTP call to itself) and applies the
     * same rules as the gateway: signature, exp/nbf, issuer and audience.
     */
    @Bean
    JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource, IdentityProperties properties) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        // Claims are validated by Spring Security below, not by Nimbus.
        processor.setJWTClaimsSetVerifier((claims, context) -> {
        });

        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<Collection<String>>(
                JwtClaimNames.AUD, aud -> aud != null && aud.contains(properties.audience()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()), audience));
        return decoder;
    }
}
