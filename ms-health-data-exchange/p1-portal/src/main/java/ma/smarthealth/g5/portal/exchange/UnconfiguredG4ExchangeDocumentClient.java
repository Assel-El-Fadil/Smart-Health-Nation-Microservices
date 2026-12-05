package ma.smarthealth.g5.portal.exchange;

import java.util.List;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@ConditionalOnProperty(name = "app.g4.mode", havingValue = "fhir")
public class UnconfiguredG4ExchangeDocumentClient implements G4ExchangeDocumentClient {
    @Override
    public List<SharedDocument> findDocument(ExchangeRequest request, UserContext user) {
        throw unavailable();
    }

    @Override
    public SharedDocumentContent readDocument(
            ExchangeRequest request, String documentReference, UserContext user) {
        throw unavailable();
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Le contrat G4 de recherche et récupération des documents n'est pas configuré");
    }
}
