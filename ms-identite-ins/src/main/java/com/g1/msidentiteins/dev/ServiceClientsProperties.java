package com.g1.msidentiteins.dev;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * Machine clients of other groups' services ({@code identity.service-clients.<name>.*}), seeded by
 * {@link DevRegisteredClientSeeder}: {@code client_credentials} only, with the scopes the receiving
 * service checks (e.g. {@code stats.read} at the gateway, {@code entrepot.ingest} in ms-entrepot-omop).
 * A client whose secret is empty is not created, so a deployment only gets the clients it configures.
 * Adding a client = adding an entry in application.yml (and its secret variable in .env).
 */
@ConfigurationProperties("identity")
public record ServiceClientsProperties(Map<String, ServiceClient> serviceClients) {

    static final Duration DEFAULT_TTL = Duration.ofMinutes(15);

    public ServiceClientsProperties {
        serviceClients = serviceClients == null ? Map.of() : Map.copyOf(serviceClients);
    }

    /**
     * One machine client.
     *
     * @param clientId       the {@code client_id} given to the other group
     * @param clientSecret   its secret (stored {@code {bcrypt}}-encoded); empty = client not created
     * @param scopes         scopes it may request with {@code grant_type=client_credentials}
     * @param accessTokenTtl access-token lifetime (default 15 min)
     */
    public record ServiceClient(String clientId, String clientSecret, Set<String> scopes, Duration accessTokenTtl) {

        public ServiceClient {
            scopes = scopes == null ? Set.of() : Set.copyOf(scopes);
            accessTokenTtl = accessTokenTtl == null ? DEFAULT_TTL : accessTokenTtl;
        }

        boolean configured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }
}
