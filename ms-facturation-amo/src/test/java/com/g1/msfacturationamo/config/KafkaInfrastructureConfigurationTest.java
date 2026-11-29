package com.g1.msfacturationamo.config;

import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Verifies that Kafka topics and {@link OutboxRelayScheduler} are only registered
 * when {@code facturation.kafka.enabled=true}.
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
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate() {
            return mock(KafkaTemplate.class);
        }

        @Bean
        TransactionTemplate transactionTemplate() {
            return mock(TransactionTemplate.class);
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Dependencies.class, KafkaInfrastructureConfiguration.class);

    @Test
    void disabledByDefaultRegistersNoTopicsOrRelay() {
        runner.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBeansOfType(NewTopic.class)).isEmpty();
            assertThat(ctx.getBeansOfType(OutboxRelayScheduler.class)).isEmpty();
        });
    }

    @Test
    void enabledRegistersThreeTopicsAndRelay() {
        runner.withPropertyValues("facturation.kafka.enabled=true")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx.getBeansOfType(OutboxRelayScheduler.class)).hasSize(1);
                    assertThat(ctx.getBeansOfType(NewTopic.class)).hasSize(3);
                    assertThat(ctx.getBeansOfType(NewTopic.class).values())
                            .extracting(NewTopic::name)
                            .containsExactlyInAnyOrder("fse.validee", "paiement.ordonne", "paiement.ordonne.DLT");
                });
    }
}
