package {{PACKAGE}};

/** Contrat provisoire; a valider avant exposition de l'API. */
public record CreateExchangeRequestRequest(
    String patientReference,
    String sourceHospitalReference,
    String documentReference,
    String purposeOfUse
) {}
