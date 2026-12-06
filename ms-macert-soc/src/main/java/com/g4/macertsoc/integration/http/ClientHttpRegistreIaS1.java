package com.g4.macertsoc.integration.http;

import com.g4.macertsoc.config.MacertProperties;
import com.g4.macertsoc.integration.ClientJetonSysteme;
import com.g4.macertsoc.integration.ClientRegistreIaS1;
import com.g4.macertsoc.integration.ClientsHttp;
import com.g4.macertsoc.integration.JetonSystemeIndisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Optional;

/**
 * Client REST de S1 ({@code ms-ai-grc}, §10.4, D10).
 * Non bloquant : délai d'attente de 2 s, retourne {@link Optional#empty()} en cas d'indisponibilité.
 */
@Component
@ConditionalOnProperty(name = "macert.stubs-enabled", havingValue = "false", matchIfMissing = true)
public class ClientHttpRegistreIaS1 implements ClientRegistreIaS1 {

    private static final Logger log = LoggerFactory.getLogger(ClientHttpRegistreIaS1.class);

    private final RestClient restClient;
    private final MacertProperties proprietes;
    private final ClientJetonSysteme jetons;

    @Autowired
    public ClientHttpRegistreIaS1(RestClient.Builder builder, MacertProperties proprietes, ClientJetonSysteme jetons) {
        this(ClientsHttp.construire(builder, Duration.ofSeconds(2), Duration.ofSeconds(2)), proprietes, jetons);
    }

    protected ClientHttpRegistreIaS1(RestClient restClient, MacertProperties proprietes, ClientJetonSysteme jetons) {
        this.restClient = restClient;
        this.proprietes = proprietes;
        this.jetons = jetons;
    }

    @Override
    public Optional<InfoIaS1> lireIa(String iaId) {
        if (iaId == null || iaId.isBlank()) {
            return Optional.empty();
        }
        String base = proprietes.services().s1BaseUrl().replaceAll("/+$", "");
        try {
            String jeton = jetons.obtenirJeton();
            InfoIaS1 info = restClient.get()
                    .uri(base + "/api/v1/ai-grc/ia/{iaId}", iaId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jeton)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(InfoIaS1.class);
            return Optional.ofNullable(info);
        } catch (JetonSystemeIndisponibleException | RestClientException e) {
            log.warn("Lecture S1 non bloquante ignorée pour l'IA {} : {}", iaId, e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
