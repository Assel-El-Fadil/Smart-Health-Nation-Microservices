package {{PACKAGE}};

/** Structure G5 - a completer avec les contrats API valides. */
public enum ExchangeRequestStatus {
    REQUESTED,
    IDENTITY_CHECK_PENDING,
    ACCESS_CHECK_PENDING,
    CONSENT_PENDING,
    APPROVED,
    DENIED,
    DOCUMENT_AVAILABLE,
    COMPLETED,
    FAILED
}
