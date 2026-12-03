package com.g1.msfacturationamo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for Kafka outbox relay and consumer ({@code facturation.kafka.*}).
 * Disabled by default so existing dev/test flows work without a Kafka broker.
 */
@ConfigurationProperties(prefix = "facturation.kafka")
public record FacturationKafkaProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue Topics topics,
        @DefaultValue Relay relay,
        @DefaultValue Consumer consumer
) {
    @ConstructorBinding
    public FacturationKafkaProperties {
    }

    /** Convenience 3-arg constructor for unit tests. */
    public FacturationKafkaProperties(boolean enabled, Topics topics, Relay relay) {
        this(enabled, topics, relay, new Consumer(1000L, 2L));
    }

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

    public record Consumer(
            @DefaultValue("1000") long retryIntervalMs,
            @DefaultValue("2") long maxRetries
    ) {
    }
}
