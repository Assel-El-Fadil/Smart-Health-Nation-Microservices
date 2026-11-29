package com.g1.msfacturationamo.payment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for {@link FseStatusTransition}. */
class FseStatusTransitionTest {

    @ParameterizedTest
    @CsvSource({
            "VALIDEE, PAID, true",
            "VALIDEE, REJECTED, true",
            "RECUE, PAID, false",
            "RECUE, REJECTED, false",
            "PAID, PAID, false",
            "PAID, REJECTED, false",
            "REJECTED, PAID, false",
            "REJECTED, REJECTED, false",
            "REJETEE, PAID, false",
            "REJETEE, REJECTED, false",
            "VALIDEE, UNKNOWN, false",
            "VALIDEE, REJETEE, false"
    })
    void transitionRulesMatchSpecification(String currentStatus, String targetStatus, boolean expected) {
        assertThat(FseStatusTransition.canTransition(currentStatus, targetStatus)).isEqualTo(expected);
    }

    @Test
    void nullValuesAreNeverAllowed() {
        assertThat(FseStatusTransition.canTransition(null, "PAID")).isFalse();
        assertThat(FseStatusTransition.canTransition("VALIDEE", null)).isFalse();
        assertThat(FseStatusTransition.isValidPaymentTarget(null)).isFalse();
    }
}
