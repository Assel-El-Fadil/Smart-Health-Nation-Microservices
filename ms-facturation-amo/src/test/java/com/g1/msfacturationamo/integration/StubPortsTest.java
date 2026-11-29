package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.FraudCheckCommand;
import com.g1.msfacturationamo.web.dto.FraudDecision;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** The stubs are deliberately conservative: no invented authorization, amount or event. */
class StubPortsTest {

    private final StubPrescriptionVerificationPort prescriptionPort = new StubPrescriptionVerificationPort();
    private final StubConsentCheckPort consentPort = new StubConsentCheckPort();
    private final StubFraudCheckPort fraudPort = new StubFraudCheckPort();
    private final StubLiquidationPort liquidationPort = new StubLiquidationPort();
    private final NoOpFseValidatedEventPublisher eventPublisher = new NoOpFseValidatedEventPublisher();

    @Test
    void wellFormedPrescriptionReferenceIsAccepted() {
        PrescriptionVerification result = prescriptionPort.verify("ORD-2026-00318");

        assertThat(result.valid()).isTrue();
        assertThat(result.reason()).isNull();
    }

    @Test
    void malformedPrescriptionReferencesAreRejectedWithoutAuthorization() {
        for (String reference : new String[] {"ORD-26-00318", "ORD-2026-318", "ABC-2026-00318", "", null}) {
            PrescriptionVerification result = prescriptionPort.verify(reference);

            assertThat(result.valid()).isFalse();
            assertThat(result.reason()).isEqualTo("PRESCRIPTION_INVALIDE");
        }
    }

    @Test
    void consentStubAlwaysAllowsCare() {
        assertThat(consentPort.careAllowed("INS-MA-2026-77120345")).isTrue();
    }

    @Test
    void fraudStubAcceptsWithoutCallingAnExternalService() {
        FraudDecision decision = fraudPort.check(new FraudCheckCommand(
                "INS-MA-2026-77120345", "CIP-3400930123456",
                new BigDecimal("24.50"), "INPE-PH-00881"));

        assertThat(decision.decision()).isEqualTo("ACCEPTE");
        assertThat(decision.reason()).isEqualTo("STUB");
    }

    @Test
    void liquidationStubComputesNoAmountAndNoIdentifier() {
        LiquidationResult result = liquidationPort.liquidate(new LiquidationCommand(
                "INS-MA-2026-77120345", true, "CNOPS", "CIP-3400930123456", 2,
                new BigDecimal("24.50"), LocalDate.of(2026, 11, 28)));

        assertThat(result.statutLiquidation()).isEqualTo("EN_ATTENTE_LIQUIDATION");
        assertThat(result.baseTnr()).isNull();
        assertThat(result.tauxAmoApplique()).isNull();
        assertThat(result.partAmoRembourse()).isNull();
        assertThat(result.resteACharge()).isNull();
        assertThat(result.liquidationId()).isNull();
    }

    @Test
    void noOpPublisherAcceptsAnEventWithoutEmittingAnything() {
        FseValidatedEvent event = new FseValidatedEvent(
                "FSE-PH-2026-00417", "INS-MA-2026-77120345", "DISP-2026-00417", "corr-123");

        assertThatCode(() -> eventPublisher.publish(event)).doesNotThrowAnyException();
    }
}
