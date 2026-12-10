package com.g4.msmdpclinique.config;

import com.g4.msmdpclinique.integration.kafka.DischargeAckProducer;
import com.g4.msmdpclinique.integration.kafka.DispensationRejected;
import com.g4.msmdpclinique.integration.kafka.TopicBRejected;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.ConsumerAwareRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * The error handling shared by our Kafka consumers. Spring Boot builds the consumer and producer factories and
 * the {@code KafkaTemplate} (String keys and values) from {@code spring.kafka.*}; a bean of this type is applied
 * to every listener container.
 *
 * <p>A refused message ({@link DispensationRejected}, {@link TopicBRejected}) goes straight to {@code <topic>.dlq}, on the same
 * partition. Any other failure (MongoDB briefly down...) is retried, then also dead-lettered, so that one bad
 * message never blocks the partition. A dead-lettered Topic B message is also acknowledged to G5 as
 * {@code FAILED}.
 */
@Configuration
public class KafkaConfig {

    static final String DEAD_LETTER_SUFFIX = ".dlq";
    private static final long RETRY_INTERVAL_MS = 1_000;
    private static final long RETRIES = 3;
    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> template, DischargeAckProducer acks,
                                          MdpProperties properties) {
        DeadLetterPublishingRecoverer deadLetters = new DeadLetterPublishingRecoverer(template,
                (record, failure) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition()));
        ConsumerAwareRecordRecoverer recoverer = (record, consumer, failure) -> {
            deadLetters.accept(record, consumer, failure);
            if (properties.kafka().topics().inboundB().equals(record.topic())) {
                try {
                    acks.failed(record.value() instanceof String payload ? payload : null, failure);
                } catch (RuntimeException notSent) {
                    // The message is dead-lettered already: handling it again would only duplicate it there.
                    log.warn("FAILED acknowledgement not sent for offset {}: {}", record.offset(), notSent.toString());
                }
            }
        };
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer,
                new FixedBackOff(RETRY_INTERVAL_MS, RETRIES));
        handler.addNotRetryableExceptions(DispensationRejected.class, TopicBRejected.class);
        return handler;
    }
}
