package com.g1.msfacturationamo.web.dto;

/** decision is either ACCEPTE or REJETE. */
public record FraudDecision(String decision, String reason) {
}
