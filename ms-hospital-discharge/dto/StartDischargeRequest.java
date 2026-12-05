package {{PACKAGE}};

/** Contrat provisoire; a valider avant exposition de l'API. */
public record StartDischargeRequest(
    String patientReference,
    String encounterReference,
    String dischargeDecisionReference
) {}
