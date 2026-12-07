package ma.smarthealth.g5.portal.client;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import ma.smarthealth.g5.portal.discharge.LocalDischargeToken;
import ma.smarthealth.g5.portal.patient.EncounterSummary;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/** Reads the shared in-memory catalogue using the verified local physician identity. */
@Component
@Profile("local & !mysql & !prod & !production")
@ConditionalOnProperty(name="app.auth.mode", havingValue="mock")
public class LocalEncounterCatalog {
    private final RestClient client;
    private final JwtDecoder decoder;
    private final LocalDischargeToken tokens;
    public LocalEncounterCatalog(@Value("${app.discharge.base-url:http://localhost:8014}") String baseUrl,
            JwtDecoder decoder, LocalDischargeToken tokens) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.decoder = decoder;
        this.tokens = tokens;
    }
    public List<EncounterSummary> encounters(String ins, UserContext user) {
        String token = tokens.forUser(user, decoder.decode(user.accessToken()));
        try {
            var body = client.get().uri("/api/local/catalog/patients/{ins}/encounters", ins)
                    .headers(h -> h.setBearerAuth(token)).retrieve().body(LocalEncounter[].class);
            if (body == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalogue local indisponible");
            return Arrays.stream(body).map(e -> new EncounterSummary(e.encounterId(), e.status(),
                    "IMP".equals(e.encounterClass()) ? "Hospitalisation" : "Consultation",
                    e.startDate() == null ? null : e.startDate().toString(),
                    e.endDate() == null ? null : e.endDate().toString(), e.hospitalId(),
                    e.doctorName() == null ? e.doctorInpe() : e.doctorName(), e.motif())).toList();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 401)
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Le service de sortie refuse la session locale : vérifiez son profil actif et le secret partagé.", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalogue local des séjours indisponible", e);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalogue local des séjours indisponible", e);
        }
    }
    private record LocalEncounter(String encounterId, String encounterClass, String status, String motif,
            Instant startDate, Instant endDate, String doctorInpe, String doctorName, String hospitalId) {}
}
