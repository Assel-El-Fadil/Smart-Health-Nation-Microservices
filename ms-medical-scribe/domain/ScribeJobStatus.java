package {{PACKAGE}};

/** Structure G5 - a completer avec les contrats API valides. */
public enum ScribeJobStatus {
    CREATED,
    AUDIO_RECEIVED,
    TRANSCRIBING,
    DRAFT_READY,
    AWAITING_MEDICAL_VALIDATION,
    VALIDATED,
    REJECTED,
    PUBLISHED_TO_DPI,
    FAILED
}
