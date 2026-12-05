package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import com.g1.msfacturationamo.payment.PaymentOrderedConsumer;
import com.g1.msfacturationamo.payment.PaymentProcessingService;
import com.g1.msfacturationamo.payment.PaymentTraceRepository;
import com.g1.msfacturationamo.payment.ProcessedEventRepository;
import com.g1.msfacturationamo.repository.FseConsultationRepository;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Verifies that Kafka topics, {@link OutboxRelayScheduler}, {@link PaymentOrderedConsumer},
 * and {@link CommonErrorHandler} are only registered when {@code facturation.kafka.enabled=true}.
 */
class KafkaInfrastructureConfigurationTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(FacturationKafkaProperties.class)
    static class Dependencies {
        @Bean
        OutboxEventRepository outboxEventRepository() {
            return mock(OutboxEventRepository.class);
        }

        @Bean
        FsePharmacyRepository fsePharmacyRepository() {
            return mock(FsePharmacyRepository.class);
        }

        @Bean
        FseConsultationRepository fseConsultationRepository() {
            return mock(FseConsultationRepository.class);
        }

        @Bean
        ProcessedEventRepository processedEventRepository() {
            return mock(ProcessedEventRepository.class);
        }

        @Bean
        PaymentTraceRepository paymentTraceRepository() {
            return mock(PaymentTraceRepository.class);
        }

        @Bean
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate() {
            return mock(KafkaTemplate.class);
        }

        @Bean
        TransactionTemplate transactionTemplate() {
            return mock(TransactionTemplate.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Dependencies.class, KafkaInfrastructureConfiguration.class);

    @Test
    void disabledByDefaultRegistersNoTopicsRelayOrConsumer() {
        runner.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBeansOfType(NewTopic.class)).isEmpty();
            assertThat(ctx.getBeansOfType(OutboxRelayScheduler.class)).isEmpty();
            assertThat(ctx.getBeansOfType(PaymentProcessingService.class)).isEmpty();
            assertThat(ctx.getBeansOfType(PaymentOrderedConsumer.class)).isEmpty();
            assertThat(ctx.getBeansOfType(CommonErrorHandler.class)).isEmpty();
        });
    }

    @Test
    void enabledRegistersTopicsRelayConsumerAndDltHandler() {
        runner.withPropertyValues("facturation.kafka.enabled=true")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx.getBeansOfType(OutboxRelayScheduler.class)).hasSize(1);
                    assertThat(ctx.getBeansOfType(PaymentProcessingService.class)).hasSize(1);
                    assertThat(ctx.getBeansOfType(PaymentOrderedConsumer.class)).hasSize(1);
                    assertThat(ctx.getBeansOfType(CommonErrorHandler.class)).hasSize(1);
                    assertThat(ctx.getBeansOfType(NewTopic.class)).hasSize(3);
                    assertThat(ctx.getBeansOfType(NewTopic.class).values())
                            .extracting(NewTopic::name)
                            .containsExactlyInAnyOrder("fse.validee", "paiement.ordonne", "paiement.ordonne.DLT");
                });
    }
}
