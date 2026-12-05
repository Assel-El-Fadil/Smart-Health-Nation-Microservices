package ma.smarthealth.g5.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ma.smarthealth.g5.portal.exchange.ExchangeRequest;
import ma.smarthealth.g5.portal.exchange.ExchangeRequestStatus;
import ma.smarthealth.g5.portal.exchange.UnconfiguredG4ExchangeDocumentClient;
import ma.smarthealth.g5.portal.security.UserContext;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class UnconfiguredG4ExchangeDocumentClientTests {
    @Test
    void realDocumentRoutesFailExplicitlyUntilG4ContractIsConfigured() {
        var client = new UnconfiguredG4ExchangeDocumentClient();
        var request = new ExchangeRequest(1, "request-ref", "INS-001", "patient-ref", null,
                "INPE-001", "HOSPITAL-SOURCE", "HOSPITAL-TARGET", "COMPTE_RENDU",
                null, "Continuity of care", ExchangeRequestStatus.AUTHORIZED, null, null);
        var user = new UserContext("user-1", "INPE-001", "Doctor", "MEDECIN",
                java.util.List.of("HOSPITAL-TARGET"), "HOSPITAL-TARGET", "token");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> client.findDocument(request, user));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }
}
