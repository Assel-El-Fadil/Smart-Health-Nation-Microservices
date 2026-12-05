package {{PACKAGE}};

/** Structure G5 - a completer avec les contrats API valides. */
public enum DischargeStatus {
    CREATED,
    DOCUMENT_PREPARATION,
    WAITING_VALIDATIONS,
    BLOCKED,
    READY_FOR_DEPARTURE,
    DEPARTURE_CONFIRMED,
    SYNC_PENDING,
    SYNC_FAILED,
    COMPLETED,
    CANCELLED
}
