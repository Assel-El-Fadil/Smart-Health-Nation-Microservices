package {{PACKAGE}};

/** Contrat provisoire; a valider avant exposition de l'API. */
public record StartScribeJobRequest(
    String encounterReference,
    String audioObjectReference,
    String language
) {}
