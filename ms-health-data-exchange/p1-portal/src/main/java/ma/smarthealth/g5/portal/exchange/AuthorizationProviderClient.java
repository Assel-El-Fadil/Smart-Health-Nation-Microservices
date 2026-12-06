package ma.smarthealth.g5.portal.exchange;

public interface AuthorizationProviderClient {
    AuthorizationDecision evaluate(ExchangeRequest request);

    record AuthorizationDecision(ExchangeRequestStatus status) {
    }
}
