package com.g1.msfacturationamo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** HTTP clients used for interservice calls. Base URLs come from properties, never from Java. */
@Configuration(proxyBeanMethods = false)
public class HttpClientConfig {

    /** Client for ms-identite-ins; the URL is supplied by the adapter (task 7/8) from config. */
    @Bean("identityRestClient")
    RestClient identityRestClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        return builder.requestFactory(requestFactory).build();
    }
}
