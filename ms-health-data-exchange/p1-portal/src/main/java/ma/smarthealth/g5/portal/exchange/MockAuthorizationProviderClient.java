package ma.smarthealth.g5.portal.exchange;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "mock", matchIfMissing = true)
public class MockAuthorizationProviderClient implements AuthorizationProviderClient {
    private final ExchangeRequestStatus mockDecision;

    public MockAuthorizationProviderClient(
            @Value("${app.exchange.authorization.mock-decision:AWAITING_AUTHORIZATION}") String decision) {
        this.mockDecision = ExchangeRequestStatus.valueOf(decision.trim().toUpperCase());
        if (mockDecision != ExchangeRequestStatus.AWAITING_AUTHORIZATION
                && mockDecision != ExchangeRequestStatus.AUTHORIZED
                && mockDecision != ExchangeRequestStatus.REJECTED
                && mockDecision != ExchangeRequestStatus.EXPIRED) {
            throw new IllegalArgumentException("Invalid mock exchange authorization decision");
        }
    }

    @Override
    public AuthorizationDecision evaluate(ExchangeRequest request) {
        return new AuthorizationDecision(mockDecision);
    }
}
