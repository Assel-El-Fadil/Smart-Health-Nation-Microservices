package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher;
import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxFseValidatedEventPublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires outbox/Kafka publisher beans based on {@code facturation.kafka.enabled} (default {@code false}).
 *
 * <p>Bean resolution matrix — exactly one {@link FseValidatedEventPublisher} is always present:
 * <ul>
 *   <li>{@code facturation.kafka.enabled=true} (stubs on or off): {@link OutboxFseValidatedEventPublisher}</li>
 *   <li>{@code facturation.kafka.enabled=false} (stubs on or off): {@link NoOpFseValidatedEventPublisher}</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class OutboxKafkaConfiguration {

    @Bean
    @ConditionalOnProperty(name = "facturation.kafka.enabled", havingValue = "true")
    @ConditionalOnMissingBean(FseValidatedEventPublisher.class)
    FseValidatedEventPublisher outboxFseValidatedEventPublisher(
            OutboxEventRepository repository,
            ObjectMapper objectMapper) {
        return new OutboxFseValidatedEventPublisher(repository, objectMapper);
    }

    @Bean
    @ConditionalOnProperty(name = "facturation.kafka.enabled", havingValue = "false", matchIfMissing = true)
    @ConditionalOnMissingBean(FseValidatedEventPublisher.class)
    FseValidatedEventPublisher noOpFallbackFseValidatedEventPublisher() {
        return new NoOpFseValidatedEventPublisher();
    }
}
