package com.g1.msidentiteins.dev;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * DEV PROFILE ONLY: inserts the dev clients if they do not exist yet. Never active outside the
 * {@code dev} profile.
 * <ul>
 *     <li>the platform dev client: frontend login (authorization_code + PKCE, refresh_token) and
 *     client_credentials;</li>
 *     <li>the back-office client: client_credentials with the {@code comptes.gestion} scope, to call
 *     the account-management API.</li>
 * </ul>
 */
@Component
@Profile("dev")
@EnableConfigurationProperties({DevClientProperties.class, DevBackofficeClientProperties.class})
class DevRegisteredClientSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevRegisteredClientSeeder.class);

    private final RegisteredClientRepository clients;
    private final PasswordEncoder passwordEncoder;
    private final DevClientProperties properties;
    private final DevBackofficeClientProperties backoffice;

    DevRegisteredClientSeeder(RegisteredClientRepository clients, PasswordEncoder passwordEncoder,
                              DevClientProperties properties, DevBackofficeClientProperties backoffice) {
        this.clients = clients;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.backoffice = backoffice;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(properties.clientId())
                .clientIdIssuedAt(Instant.now())
                .clientSecret(passwordEncoder.encode(properties.clientSecret()))
                .clientName("Platform dev client")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(properties.redirectUri())
                .scope(OidcScopes.OPENID)
                .scope(OidcScopes.PROFILE)
                .clientSettings(ClientSettings.builder()
                        .requireProofKey(true)                  // PKCE for authorization_code
                        .build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(properties.accessTokenTtl())
                        .reuseRefreshTokens(false)              // rotate refresh tokens
                        .build())
                .build());

        seed(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(backoffice.clientId())
                .clientIdIssuedAt(Instant.now())
                .clientSecret(passwordEncoder.encode(backoffice.clientSecret()))
                .clientName("Platform back-office (dev)")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scope(MethodSecurityConfig.ACCOUNT_MANAGEMENT_SCOPE)
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(backoffice.accessTokenTtl())
                        .build())
                .build());
    }

    private void seed(RegisteredClient client) {
        if (clients.findByClientId(client.getClientId()) != null) {
            log.info("Dev OAuth2 client '{}' already registered", client.getClientId());
            return;
        }
        try {
            clients.save(client);
            log.info("Seeded dev OAuth2 client '{}' (dev profile only)", client.getClientId());
        } catch (DuplicateKeyException e) {
            // Another instance seeded it concurrently (unique index on client_id).
            log.info("Dev OAuth2 client '{}' already registered", client.getClientId());
        }
    }
}
