package com.g1.msfacturationamo.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Apache Kafka (KRaft) for integration tests: uses Testcontainers {@code apache/kafka:3.9.0}
 * when Docker is available, or an external broker via {@code IT_KAFKA_BOOTSTRAP_SERVERS}.
 */
public final class TestKafka {

    public static final String DISABLED_REASON =
            "Needs Docker (Testcontainers) or IT_KAFKA_BOOTSTRAP_SERVERS + TestPostgres";

    private static final String EXTERNAL_BOOTSTRAP = System.getenv("IT_KAFKA_BOOTSTRAP_SERVERS");
    private static final DockerImageName KAFKA_IMAGE = DockerImageName.parse("apache/kafka:3.9.0");
    private static KafkaContainer sharedContainer;

    private TestKafka() {
    }

    /** For {@code @EnabledIf("com.g1.msfacturationamo.support.TestKafka#available")}. */
    public static boolean available() {
        return TestPostgres.available() && (EXTERNAL_BOOTSTRAP != null || dockerAvailable());
    }

    public static void register(DynamicPropertyRegistry registry) {
        String bootstrap = bootstrapServers();
        registry.add("spring.kafka.bootstrap-servers", () -> bootstrap);
    }

    public static String bootstrapServers() {
        if (EXTERNAL_BOOTSTRAP != null) {
            return EXTERNAL_BOOTSTRAP;
        }
        return startShared().getBootstrapServers();
    }

    public static KafkaContainer newDedicatedContainer() {
        KafkaContainer dedicated = new KafkaContainer(KAFKA_IMAGE)
                .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");
        dedicated.start();
        return dedicated;
    }

    @SuppressWarnings("resource")
    private static synchronized KafkaContainer startShared() {
        if (sharedContainer == null) {
            sharedContainer = new KafkaContainer(KAFKA_IMAGE)
                    .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");
            sharedContainer.start();
        }
        return sharedContainer;
    }

    private static boolean dockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable e) {
            return false;
        }
    }
}
