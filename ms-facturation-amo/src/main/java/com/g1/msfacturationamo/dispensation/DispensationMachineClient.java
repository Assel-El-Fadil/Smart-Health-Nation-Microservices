package com.g1.msfacturationamo.dispensation;

import com.fasterxml.jackson.databind.JsonNode;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatusCode;
import org.springframework.util.Assert;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class DispensationMachineClient {
    private final RestClient rest;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final String dpiUrl;

    public DispensationMachineClient(RestClient rest, String tokenUrl, String clientId, String clientSecret,
                                     String dpiUrl) {
        Assert.hasText(tokenUrl, "L’URL de jeton du consommateur dispensation est requise.");
        Assert.hasText(clientId, "Le client machine du consommateur dispensation est requis.");
        Assert.hasText(clientSecret, "Le secret du client machine dispensation est requis.");
        Assert.hasText(dpiUrl, "L’URL de base du DPI est requise pour vérifier les ordonnances.");
        this.rest = rest;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.dpiUrl = dpiUrl.replaceAll("/+$", "");
    }

    String token() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("scope", "prescriptions.read");
        JsonNode response = rest.post().uri(tokenUrl)
                .headers(headers -> headers.setBasicAuth(encode(clientId), encode(clientSecret)))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve()
                .onStatus(HttpStatusCode::isError, (request, failure) -> {
                    throw new IllegalStateException("Jeton machine indisponible, HTTP " + failure.getStatusCode().value());
                })
                .body(JsonNode.class);
        if (response == null || !response.path("access_token").isTextual()
                || response.path("access_token").textValue().isBlank()) {
            throw new IllegalStateException("Jeton du client machine indisponible.");
        }
        return response.path("access_token").textValue();
    }

    PrescriptionVerification verify(String ins, String prescriptionId, String token) {
        JsonNode bundle = rest.get().uri(dpiUrl + "/fhir/v1/mdp/MedicationRequest?patient={ins}", ins)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .onStatus(HttpStatusCode::isError, (request, failure) -> {
                    throw new IllegalStateException("Vérification DPI indisponible, HTTP " + failure.getStatusCode().value());
                })
                .body(JsonNode.class);
        if (bundle == null || !"Bundle".equals(bundle.path("resourceType").asText())
                || !"searchset".equals(bundle.path("type").asText())) {
            throw new IllegalStateException("Réponse ordonnance DPI invalide.");
        }
        int matches = 0;
        boolean valid = false;
        for (JsonNode entry : bundle.path("entry")) {
            JsonNode prescription = entry.path("resource");
            if ("MedicationRequest".equals(prescription.path("resourceType").asText())
                    && prescriptionId.equals(prescription.path("id").asText())) {
                matches++;
                valid = switch (prescription.path("status").asText()) {
                    case "active", "completed" -> true;
                    default -> false;
                };
            }
        }
        for (JsonNode link : bundle.path("link")) {
            if ("next".equals(link.path("relation").asText())) {
                throw new IllegalStateException("Résultat DPI paginé : vérification incomplète.");
            }
        }
        return new PrescriptionVerification(matches == 1 && valid,
                matches == 1 && valid ? null : "PRESCRIPTION_INVALIDE");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
