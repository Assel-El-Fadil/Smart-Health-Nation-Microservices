package com.g1.msfacturationamo.payment;

/**
 * Thrown when a {@code paiement.ordonne} message targets an unknown {@code fse_id}.
 * Triggers consumer retry with backoff followed by dead-lettering to {@code paiement.ordonne.DLT}.
 */
public class UnknownFseException extends RuntimeException {

    public UnknownFseException(String fseId) {
        super("Unknown fse_id: " + fseId);
    }
}
