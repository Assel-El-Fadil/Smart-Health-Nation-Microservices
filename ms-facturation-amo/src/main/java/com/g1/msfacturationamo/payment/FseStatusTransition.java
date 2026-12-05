package com.g1.msfacturationamo.payment;

import java.util.Set;

/**
 * Pure FSE status transition rules for payment settlement events.
 *
 * <p>Note on statuses:
 * <ul>
 *   <li>{@code REJETEE} is set synchronously at submission time for formal/eligibility errors.</li>
 *   <li>{@code PAID} and {@code REJECTED} are set asynchronously by the {@code paiement.ordonne} consumer.</li>
 * </ul>
 * Only {@code VALIDEE -> PAID} and {@code VALIDEE -> REJECTED} are valid transitions.
 */
public final class FseStatusTransition {

    public static final String STATUS_VALIDEE = "VALIDEE";
    public static final String TARGET_PAID = "PAID";
    public static final String TARGET_REJECTED = "REJECTED";
    private static final Set<String> ALLOWED_TARGETS = Set.of(TARGET_PAID, TARGET_REJECTED);

    private FseStatusTransition() {
    }

    /** Returns true if {@code targetStatus} is a recognized payment outcome ({@code PAID} or {@code REJECTED}). */
    public static boolean isValidPaymentTarget(String targetStatus) {
        return targetStatus != null && ALLOWED_TARGETS.contains(targetStatus);
    }

    /** Returns true iff transitioning from {@code currentStatus} to {@code targetStatus} is legal. */
    public static boolean canTransition(String currentStatus, String targetStatus) {
        return STATUS_VALIDEE.equals(currentStatus) && isValidPaymentTarget(targetStatus);
    }
}
