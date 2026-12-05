package ma.smarthealth.g5.portal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;
import java.util.List;
import ma.smarthealth.g5.portal.exchange.ExchangeRequest;
import ma.smarthealth.g5.portal.exchange.ExchangeRequestStatus;
import ma.smarthealth.g5.portal.exchange.FhirG4ExchangeDocumentClient;
import ma.smarthealth.g5.portal.security.UserContext;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class FhirG4ExchangeDocumentClientTests {
    @Test
    void discoversSourceMatchedDocumentsAndStreamsTheFileThroughG4() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://g4.test/fhir/v1/mdp");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        var client = new FhirG4ExchangeDocumentClient(builder.build());
        server.expect(requestTo(
                        "http://g4.test/fhir/v1/mdp/DocumentReference?patient=pat-001&type=compte_rendu_pdf"))
                .andExpect(request -> assertTrue(request.getHeaders().getFirst("Authorization").startsWith("Bearer ")))
                .andRespond(withSuccess("""
                        {"resourceType":"Bundle","type":"collection","entry":[
                          {"resource":{"resourceType":"DocumentReference","id":"doc-1","status":"current",
                            "date":"2026-11-20T09:30:00+01:00","description":"Compte rendu",
                            "context":{"encounter":[{"reference":"Encounter/cons-042"}]},
                            "content":[{"attachment":{"url":"/fhir/v1/mdp/files/patient-pat-001/consult-cons-042/report.pdf"}}]}}
                        ]}
                        """, MediaType.parseMediaType("application/fhir+json")));
        server.expect(requestTo("http://g4.test/fhir/v1/mdp/Encounter?patient=pat-001"))
                .andExpect(request -> assertTrue(request.getHeaders().getFirst("Authorization").startsWith("Bearer ")))
                .andRespond(withSuccess("""
                        {"resourceType":"Bundle","type":"collection","entry":[
                          {"resource":{"resourceType":"Encounter","id":"cons-042",
                            "serviceProvider":{"reference":"Organization/CHU-SOURCE"}}}
                        ]}
                        """, MediaType.parseMediaType("application/fhir+json")));
        byte[] pdf = new byte[]{'%','P','D','F', 1};
        server.expect(requestTo(
                        "http://g4.test/fhir/v1/mdp/files/patient-pat-001/consult-cons-042/report.pdf"))
                .andExpect(request -> assertTrue(request.getHeaders().getFirst("Authorization").startsWith("Bearer ")))
                .andRespond(withSuccess(pdf, MediaType.APPLICATION_PDF));

        var request = new ExchangeRequest(1, "request-ref", "INS-001", "pat-001", "cons-042",
                "uid-42", "INPE-001", "CHU-SOURCE", "CHU-TARGET", "compte_rendu_pdf",
                null, "Continuité des soins", ExchangeRequestStatus.AWAITING_AUTHORIZATION,
                Instant.parse("2026-11-20T08:30:00Z"), Instant.parse("2026-11-20T08:30:00Z"));
        var user = new UserContext("uid-42", "INPE-001", "Doctor", "MEDECIN", List.of("MEDECIN"),
                List.of("CHU-TARGET"), "CHU-TARGET", "g1-user-token");

        var documents = client.findDocument(request, user);
        assertEquals(1, documents.size());
        assertEquals("doc-1", documents.get(0).documentReference());
        assertEquals("patient-pat-001/consult-cons-042/report.pdf", documents.get(0).storageKey());
        assertEquals("CHU-SOURCE", documents.get(0).sourceHospitalId());
        assertTrue(client.checksAuthorizationOnDocumentRead());

        var content = client.readDocument(request, documents.get(0).storageKey(), user);
        assertEquals("application/pdf", MediaType.parseMediaType(content.mediaType()).toString());
        assertArrayEquals(pdf, content.content());
        server.verify();
    }
}
