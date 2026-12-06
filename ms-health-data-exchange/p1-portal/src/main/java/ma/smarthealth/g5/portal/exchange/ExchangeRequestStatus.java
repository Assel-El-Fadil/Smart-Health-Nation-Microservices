package ma.smarthealth.g5.portal.exchange;

public enum ExchangeRequestStatus {
    PENDING,
    AWAITING_AUTHORIZATION,
    AUTHORIZED,
    REJECTED,
    EXPIRED,
    COMPLETED,
    FAILED
}
