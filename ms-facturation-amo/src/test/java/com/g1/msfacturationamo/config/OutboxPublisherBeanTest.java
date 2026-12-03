package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher;
import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxFseValidatedEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Verifies the publisher-bean invariant across all 4 combinations of
 * {@code facturation.kafka.enabled} (true/false) x {@code app.stubs.enabled} (true/false)
 * and both configuration registration orders: there is ALWAYS exactly one
 * {@link FseValidatedEventPublisher} bean (never zero, never two).
 */
class OutboxPublisherBeanTest {

    @Configuration(proxyBeanMethods = false)
    static class OutboxDependencies {
        @Bean
        OutboxEventRepository outboxEventRepository() {
            return mock(OutboxEventRepository.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    private final ApplicationContextRunner stubFirstRunner = new ApplicationContextRunner()
            .withUserConfiguration(OutboxDependencies.class, StubConfiguration.class, OutboxKafkaConfiguration.class);

    private final ApplicationContextRunner kafkaFirstRunner = new ApplicationContextRunner()
            .withUserConfiguration(OutboxDependencies.class, OutboxKafkaConfiguration.class, StubConfiguration.class);

    @Test
    void kafkaTrueStubsTrueRegistersExactlyOneOutboxPublisherRegardlessOfOrder() {
        for (ApplicationContextRunner runner : new ApplicationContextRunner[]{stubFirstRunner, kafkaFirstRunner}) {
            runner.withInitializer(c -> c.getEnvironment().setActiveProfiles("dev"))
                    .withPropertyValues("facturation.kafka.enabled=true", "app.stubs.enabled=true")
                    .run(ctx -> {
                        assertThat(ctx).hasNotFailed();
                        assertThat(ctx.getBeansOfType(FseValidatedEventPublisher.class)).hasSize(1);
                        assertThat(ctx.getBean(FseValidatedEventPublisher.class))
                                .isInstanceOf(OutboxFseValidatedEventPublisher.class);
                    });
        }
    }

    @Test
    void kafkaTrueStubsFalseRegistersExactlyOneOutboxPublisher() {
        for (ApplicationContextRunner runner : new ApplicationContextRunner[]{stubFirstRunner, kafkaFirstRunner}) {
            runner.withInitializer(c -> c.getEnvironment().setActiveProfiles("prod"))
                    .withPropertyValues("facturation.kafka.enabled=true", "app.stubs.enabled=false")
                    .run(ctx -> {
                        assertThat(ctx).hasNotFailed();
                        assertThat(ctx.getBeansOfType(FseValidatedEventPublisher.class)).hasSize(1);
                        assertThat(ctx.getBean(FseValidatedEventPublisher.class))
                                .isInstanceOf(OutboxFseValidatedEventPublisher.class);
                    });
        }
    }

    @Test
    void kafkaFalseStubsTrueRegistersExactlyOneNoOpPublisherRegardlessOfOrder() {
        for (ApplicationContextRunner runner : new ApplicationContextRunner[]{stubFirstRunner, kafkaFirstRunner}) {
            runner.withInitializer(c -> c.getEnvironment().setActiveProfiles("dev"))
                    .withPropertyValues("facturation.kafka.enabled=false", "app.stubs.enabled=true")
                    .run(ctx -> {
                        assertThat(ctx).hasNotFailed();
                        assertThat(ctx.getBeansOfType(FseValidatedEventPublisher.class)).hasSize(1);
                        assertThat(ctx.getBean(FseValidatedEventPublisher.class))
                                .isInstanceOf(NoOpFseValidatedEventPublisher.class);
                    });
        }
    }

    @Test
    void kafkaFalseStubsFalsePersisteLesEvenementsSansRelais() {
        for (ApplicationContextRunner runner : new ApplicationContextRunner[]{stubFirstRunner, kafkaFirstRunner}) {
            runner.withInitializer(c -> c.getEnvironment().setActiveProfiles("prod"))
                    .withPropertyValues("facturation.kafka.enabled=false", "app.stubs.enabled=false")
                    .run(ctx -> {
                        assertThat(ctx).hasNotFailed();
                        assertThat(ctx.getBeansOfType(FseValidatedEventPublisher.class)).hasSize(1);
                        assertThat(ctx.getBean(FseValidatedEventPublisher.class))
                                .isInstanceOf(OutboxFseValidatedEventPublisher.class);
                    });
        }
    }
}
