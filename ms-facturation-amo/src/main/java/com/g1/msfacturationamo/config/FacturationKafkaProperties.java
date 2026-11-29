package com.g1.msfacturationamo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for Kafka outbox relay and consumer ({@code facturation.kafka.*}).
 * Disabled by default so existing dev/test flows work without a Kafka broker.
 */
@ConfigurationProperties(prefix = "facturation.kafka")
public record FacturationKafkaProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue Topics topics,
        @DefaultValue Relay relay
) {
    public record Topics(
            @DefaultValue("fse.validee") String fseValidee,
            @DefaultValue("paiement.ordonne") String paiementOrdonne,
            @DefaultValue("paiement.ordonne.DLT") String paiementOrdonneDlt,
            @DefaultValue("1") int partitions,
            @DefaultValue("1") int replicas
    ) {
    }

    public record Relay(
            @DefaultValue("1000") long fixedDelayMs,
            @DefaultValue("50") int batchSize,
            @DefaultValue("5000") long sendTimeoutMs
    ) {
    }
}
