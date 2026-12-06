package com.g1.msidentiteins.dev;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * The OAuth2 client seeder runs only with {@code identity.seed-clients=true} (SEED_CLIENTS on a
 * deployed instance), and then refuses to start without the client secrets and redirect URI.
 */
class ClientSeedingSwitchTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class,
                    ValidationAutoConfiguration.class))
            .withBean(RegisteredClientRepository.class, () -> mock(RegisteredClientRepository.class))
            .withBean(PasswordEncoder.class, PasswordEncoderFactories::createDelegatingPasswordEncoder)
            .withUserConfiguration(DevRegisteredClientSeeder.class);

    @Test
    void offByDefault() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(DevRegisteredClientSeeder.class));
    }

    @Test
    void switchedOnWithoutSecretsTheServiceDoesNotStart() {
        runner.withPropertyValues("identity.seed-clients=true",
                        "identity.dev-client.client-id=platform-dev-client",
                        "identity.dev-client.access-token-ttl=15m",
                        "identity.dev-backoffice-client.client-id=platform-backoffice",
                        "identity.dev-backoffice-client.access-token-ttl=15m")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void switchedOnWithEverythingSetBothClientsAreSeeded() {
        runner.withPropertyValues("identity.seed-clients=true",
                        "identity.dev-client.client-id=platform-dev-client",
                        "identity.dev-client.client-secret=a-long-random-secret",
                        "identity.dev-client.redirect-uri=http://192.168.1.10:3000/callback",
                        "identity.dev-client.access-token-ttl=15m",
                        "identity.dev-backoffice-client.client-id=platform-backoffice",
                        "identity.dev-backoffice-client.client-secret=another-long-secret",
                        "identity.dev-backoffice-client.access-token-ttl=15m")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(DevRegisteredClientSeeder.class);
                    context.getBean(DevRegisteredClientSeeder.class).run(null);
                    verify(context.getBean(RegisteredClientRepository.class), times(2)).save(any(RegisteredClient.class));
                });
    }

    @Test
    void serviceClientsAreCreatedOnlyWhenTheirSecretIsSet() {
        runner.withPropertyValues("identity.seed-clients=true",
                        "identity.dev-client.client-id=platform-dev-client",
                        "identity.dev-client.client-secret=a-long-random-secret",
                        "identity.dev-client.redirect-uri=http://192.168.1.10:3000/callback",
                        "identity.dev-client.access-token-ttl=15m",
                        "identity.dev-backoffice-client.client-id=platform-backoffice",
                        "identity.dev-backoffice-client.client-secret=another-long-secret",
                        "identity.dev-backoffice-client.access-token-ttl=15m",
                        "identity.service-clients.entrepot-omop.client-id=entrepot-omop",
                        "identity.service-clients.entrepot-omop.client-secret=entrepot-long-secret",
                        "identity.service-clients.entrepot-omop.scopes=stats.read",
                        "identity.service-clients.dpi-ingest.client-id=dpi-ingest",
                        "identity.service-clients.dpi-ingest.client-secret=",
                        "identity.service-clients.dpi-ingest.scopes=entrepot.ingest")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    context.getBean(DevRegisteredClientSeeder.class).run(null);
                    org.mockito.ArgumentCaptor<RegisteredClient> saved = org.mockito.ArgumentCaptor.forClass(RegisteredClient.class);
                    verify(context.getBean(RegisteredClientRepository.class), times(3)).save(saved.capture());
                    RegisteredClient entrepot = saved.getAllValues().get(2);
                    assertThat(entrepot.getClientId()).isEqualTo("entrepot-omop");
                    assertThat(entrepot.getScopes()).containsExactly("stats.read");
                    assertThat(entrepot.getAuthorizationGrantTypes()).containsExactly(
                            org.springframework.security.oauth2.core.AuthorizationGrantType.CLIENT_CREDENTIALS);
                    assertThat(entrepot.getClientSecret()).startsWith("{bcrypt}");
                    assertThat(entrepot.getTokenSettings().getAccessTokenTimeToLive()).isEqualTo(java.time.Duration.ofMinutes(15));
                });
    }
}
