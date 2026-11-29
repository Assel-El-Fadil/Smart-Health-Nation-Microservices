package com.g1.msfacturationamo.payment;

/**
 * Thrown when a {@code paiement.ordonne} payload is malformed JSON or missing required fields.
 * Triggers consumer retry with backoff followed by dead-lettering to {@code paiement.ordonne.DLT}.
 */
public class InvalidPaymentEventException extends RuntimeException {

    public InvalidPaymentEventException(String message, Throwable cause) {
        super(message, cause);
    }

    public InvalidPaymentEventException(String message) {
        super(message);
    }
}
