package com.g1.msidentiteins.entity;

/** Origin of a {@link ConsentRecord}. */
public enum ConsentSource {
    /** Recorded here by ms-identite-ins (the default store until G5's exchange platform holds consents). */
    G1_FALLBACK,
    /** Received from G5 (ms-health-data-exchange, granular consents). */
    G5_EXCHANGE
}
