package com.g4.msmdpclinique.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("mdp")
public record MdpProperties(Identity identity, Kafka kafka, Minio minio, Seed seed) {

    public record Identity(String baseUrl) {
    }

    public record Kafka(Topics topics) {
        public record Topics(String outboundA, String inboundB) {
        }
    }

    public record Minio(String endpoint, String accessKey, String secretKey, String bucket) {
    }

    public record Seed(boolean enabled) {
    }
}
