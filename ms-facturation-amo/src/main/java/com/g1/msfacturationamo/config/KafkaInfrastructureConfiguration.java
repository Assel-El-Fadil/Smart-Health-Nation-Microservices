package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import com.g1.msfacturationamo.payment.InvalidPaymentEventException;
import com.g1.msfacturationamo.payment.PaymentOrderedConsumer;
import com.g1.msfacturationamo.payment.PaymentProcessingService;
import com.g1.msfacturationamo.payment.PaymentTraceRepository;
import com.g1.msfacturationamo.payment.ProcessedEventRepository;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import com.g1.msfacturationamo.repository.FseConsultationRepository;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka topics, scheduled outbox relay, and payment consumer configuration.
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

    @Bean
    PaymentProcessingService paymentProcessingService(
            FsePharmacyRepository fseRepository,
            FseConsultationRepository consultationRepository,
            ProcessedEventRepository processedEventRepository,
            PaymentTraceRepository paymentTraceRepository) {
        return new PaymentProcessingService(fseRepository, consultationRepository, processedEventRepository, paymentTraceRepository);
    }

    @Bean
    PaymentOrderedConsumer paymentOrderedConsumer(
            PaymentProcessingService processingService,
            ObjectMapper objectMapper) {
        return new PaymentOrderedConsumer(processingService, objectMapper);
    }

    @Bean
    CommonErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            FacturationKafkaProperties properties) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> new TopicPartition(properties.topics().paiementOrdonneDlt(), -1));
        DefaultErrorHandler handler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(properties.consumer().retryIntervalMs(), properties.consumer().maxRetries()));
        handler.addNotRetryableExceptions(InvalidPaymentEventException.class);
        handler.setCommitRecovered(true);
        return handler;
    }
}
