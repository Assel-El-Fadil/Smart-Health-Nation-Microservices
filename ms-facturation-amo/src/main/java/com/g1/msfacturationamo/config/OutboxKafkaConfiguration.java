package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher;
import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxFseValidatedEventPublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * En mode réel, l'outbox persiste les événements même si le relais Kafka est désactivé.
 */
@Configuration(proxyBeanMethods = false)
public class OutboxKafkaConfiguration {

    @Bean
    @ConditionalOnExpression("${facturation.kafka.enabled:false} || !${app.stubs.enabled:false}")
    @ConditionalOnMissingBean(FseValidatedEventPublisher.class)
    OutboxFseValidatedEventPublisher outboxFseValidatedEventPublisher(
            OutboxEventRepository repository,
            ObjectMapper objectMapper) {
        return new OutboxFseValidatedEventPublisher(repository, objectMapper);
    }

    @Bean
    @ConditionalOnExpression("!${facturation.kafka.enabled:false} && ${app.stubs.enabled:false}")
    @ConditionalOnMissingBean(FseValidatedEventPublisher.class)
    FseValidatedEventPublisher noOpFallbackFseValidatedEventPublisher() {
        return new NoOpFseValidatedEventPublisher();
    }
}
