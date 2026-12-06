package ma.smarthealth.g5.portal.exchange;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "oidc")
public class UnconfiguredAuthorizationProviderClient implements AuthorizationProviderClient {
    @Override
    public AuthorizationDecision evaluate(ExchangeRequest request) {
        return new AuthorizationDecision(ExchangeRequestStatus.AWAITING_AUTHORIZATION);
    }
}
