package com.g1.msfacturationamo.config;

import com.g1.msfacturationamo.integration.ConsentCheckPort;
import com.g1.msfacturationamo.integration.FraudCheckPort;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.LiquidationPort;
import com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.PrescriptionVerificationPort;
import com.g1.msfacturationamo.integration.StubConsentCheckPort;
import com.g1.msfacturationamo.integration.StubFraudCheckPort;
import com.g1.msfacturationamo.integration.StubLiquidationPort;
import com.g1.msfacturationamo.integration.StubPrescriptionVerificationPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Safe dev/test substitutes. Never active in prod: a missing real port must fail startup instead
 * of silently inventing rights, amounts, fraud decisions or events.
 * IdentityInsClient is deliberately NOT stubbed: the real HTTP adapter is always present.
 */
@Configuration(proxyBeanMethods = false)
@Profile({"dev", "test"})
@ConditionalOnProperty(name = "app.stubs.enabled", havingValue = "true")
public class StubConfiguration {

    @Bean
    @ConditionalOnMissingBean(PrescriptionVerificationPort.class)
    PrescriptionVerificationPort stubPrescriptionVerificationPort() {
        return new StubPrescriptionVerificationPort();
    }

    @Bean
    @ConditionalOnMissingBean(ConsentCheckPort.class)
    ConsentCheckPort stubConsentCheckPort() {
        return new StubConsentCheckPort();
    }

    @Bean
    @ConditionalOnMissingBean(LiquidationPort.class)
    LiquidationPort stubLiquidationPort() {
        return new StubLiquidationPort();
    }

    @Bean
    @ConditionalOnMissingBean(FraudCheckPort.class)
    FraudCheckPort stubFraudCheckPort() {
        return new StubFraudCheckPort();
    }

    @Bean
    @ConditionalOnProperty(name = "facturation.kafka.enabled", havingValue = "false", matchIfMissing = true)
    @ConditionalOnMissingBean(FseValidatedEventPublisher.class)
    FseValidatedEventPublisher noOpFseValidatedEventPublisher() {
        return new NoOpFseValidatedEventPublisher();
    }
}
