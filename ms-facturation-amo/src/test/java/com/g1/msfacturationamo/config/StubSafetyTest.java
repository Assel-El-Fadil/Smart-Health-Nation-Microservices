package com.g1.msfacturationamo.config;

import com.g1.msfacturationamo.integration.ConsentCheckPort;
import com.g1.msfacturationamo.integration.FraudCheckPort;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.LiquidationPort;
import com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.PrescriptionVerificationPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/** Stub activation is strictly dev/test + opt-in; prod must fail fast on missing real ports. */
class StubSafetyTest {

    private final ApplicationContextRunner stubRunner = new ApplicationContextRunner()
            .withUserConfiguration(StubConfiguration.class);

    @Test
    void devWithOptInRegistersAllFivePortsAndTheNoOpPublisher() {
        stubRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
                .withPropertyValues("app.stubs.enabled=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(PrescriptionVerificationPort.class)).hasSize(1);
                    assertThat(context.getBeansOfType(ConsentCheckPort.class)).hasSize(1);
                    assertThat(context.getBeansOfType(LiquidationPort.class)).hasSize(1);
                    assertThat(context.getBeansOfType(FraudCheckPort.class)).hasSize(1);
                    assertThat(context.getBeansOfType(FseValidatedEventPublisher.class)).hasSize(1);
                    assertThat(context.getBean(FseValidatedEventPublisher.class))
                            .isInstanceOf(NoOpFseValidatedEventPublisher.class);
                });
    }

    @Test
    void prodProfileNeverRegistersStubsEvenWhenThePropertyIsTrue() {
        stubRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles("prod"))
                .withPropertyValues("app.stubs.enabled=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(PrescriptionVerificationPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(ConsentCheckPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(LiquidationPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(FraudCheckPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(FseValidatedEventPublisher.class)).isEmpty();
                });
    }

    @Test
    void devWithoutOptInNeverRegistersStubs() {
        stubRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
                .withPropertyValues("app.stubs.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(PrescriptionVerificationPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(ConsentCheckPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(LiquidationPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(FraudCheckPort.class)).isEmpty();
                    assertThat(context.getBeansOfType(FseValidatedEventPublisher.class)).isEmpty();
                });
    }

    @Test
    void missingPortsMakeStartupFailExplicitly() {
        new ApplicationContextRunner()
                .withUserConfiguration(NeedsPorts.class)
                .run(context -> {
                    assertThat(context).hasFailed();
                    Throwable failure = context.getStartupFailure();
                    assertThat(hasCauseOfType(failure, UnsatisfiedDependencyException.class)
                            || hasCauseOfType(failure, NoSuchBeanDefinitionException.class)).isTrue();
                });
    }

    private static boolean hasCauseOfType(Throwable error, Class<? extends Throwable> type) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return true;
            }
        }
        return false;
    }

    /** Synthetic consumer: no stubs are registered, so the context cannot start. */
    @Configuration(proxyBeanMethods = false)
    static class NeedsPorts {

        @Bean
        Object businessService(LiquidationPort liquidationPort,
                               PrescriptionVerificationPort prescriptionVerificationPort,
                               FraudCheckPort fraudCheckPort,
                               FseValidatedEventPublisher eventPublisher) {
            return new Object();
        }
    }
}
