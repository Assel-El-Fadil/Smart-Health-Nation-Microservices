package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;
import java.util.List;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.g4.mode", havingValue = "mock", matchIfMissing = true)
public class MockG4ExchangeDocumentClient implements G4ExchangeDocumentClient {
    @Override
    public List<SharedDocument> findDocument(
            ExchangeRequest request, String documentCategory, UserContext user) {
        return List.of(new SharedDocument(
                "mock-document-" + request.id(),
                null,
                documentCategory,
                request.sourceHospitalId(),
                request.encounterId(),
                "Document fictif pour valider le parcours de partage",
                request.createdAt()));
    }

    @Override
    public SharedDocumentContent readDocument(
            ExchangeRequest request, String documentReference, UserContext user) {
        return new SharedDocumentContent("text/plain; charset=utf-8",
                "Document fictif de démonstration. Aucune donnée médicale réelle n'est contenue ici."
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
