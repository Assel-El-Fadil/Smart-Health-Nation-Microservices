package com.g4.msmdpclinique.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("mdp")
public record MdpProperties(Kafka kafka, Minio minio, Seed seed) {

    public record Kafka(Topics topics) {
        /**
         * {@code inboundB} / {@code inboundC}: G5's discharge topic and G2's dispensation topic; the dead-letter
         * topic of each is {@code <name>.dlq}. {@code outboundAck}: our answer to G5 about a discharge.
         */
        public record Topics(String outboundA, String inboundB, String inboundC, String outboundAck) {
        }
    }

    public record Minio(String endpoint, String accessKey, String secretKey, String bucket) {
    }

    public record Seed(boolean enabled) {
    }
}
