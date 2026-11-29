package com.g1.msfacturationamo.config;

import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Kafka topics and scheduled outbox relay configuration.
 * Active only when {@code facturation.kafka.enabled=true} so existing dev/test profiles
 * without a Kafka broker start without attempting broker connections or topic creation.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "facturation.kafka.enabled", havingValue = "true")
public class KafkaInfrastructureConfiguration {

    @Bean
    NewTopic fseValideeTopic(FacturationKafkaProperties properties) {
        return TopicBuilder.name(properties.topics().fseValidee())
                .partitions(properties.topics().partitions())
                .replicas(properties.topics().replicas())
                .build();
    }

    @Bean
    NewTopic paiementOrdonneTopic(FacturationKafkaProperties properties) {
        return TopicBuilder.name(properties.topics().paiementOrdonne())
                .partitions(properties.topics().partitions())
                .replicas(properties.topics().replicas())
                .build();
    }

    @Bean
    NewTopic paiementOrdonneDltTopic(FacturationKafkaProperties properties) {
        return TopicBuilder.name(properties.topics().paiementOrdonneDlt())
                .partitions(properties.topics().partitions())
                .replicas(properties.topics().replicas())
                .build();
    }

    @Bean
    OutboxRelayScheduler outboxRelayScheduler(
            OutboxEventRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            TransactionTemplate transactionTemplate,
            FacturationKafkaProperties properties) {
        return new OutboxRelayScheduler(repository, kafkaTemplate, transactionTemplate, properties);
    }
}
