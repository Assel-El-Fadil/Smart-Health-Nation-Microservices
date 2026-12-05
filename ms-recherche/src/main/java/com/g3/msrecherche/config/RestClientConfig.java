package com.g3.msrecherche.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Client HTTP vers ms-entrepot-omop. */
@Configuration(proxyBeanMethods = false)
public class RestClientConfig {

    @Bean
    RestClient entrepotOmopRestClient(RechercheProperties properties) {
        return RestClient.builder()
                .baseUrl(properties.entrepotOmop().baseUrl())
                .build();
    }
}
