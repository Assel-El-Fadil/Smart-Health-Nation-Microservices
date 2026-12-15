package com.g1.msfacturationamo.dispensation;

import com.fasterxml.jackson.databind.JsonNode;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

record DispensationMessage(PharmacyDispensationRequest request) {
    static DispensationMessage read(JsonNode message) {
        if (message == null || !"MedicationDispense".equals(message.path("resourceType").asText())
                || !"completed".equals(message.path("status").asText())) {
            throw new IllegalArgumentException("Une délivrance FHIR terminée est requise.");
        }
        JsonNode identifier = message.path("identifier").path(0);
        requireSystem(identifier, "urn:healthnation:pharmacy:dispensation");
        String lineId = text(identifier.path("value"), 64);

        JsonNode patient = message.path("subject").path("identifier");
        requireSystem(patient, "urn:ma:ins");
        String ins = text(patient.path("value"), 64);

        JsonNode performer = message.path("performer").path(0);
        String inpe = reference(performer.path("actor").path("reference"), "Practitioner/", 32);
        JsonNode office = performer.path("onBehalfOf").path("reference");
        String officeId = office.isMissingNode() ? null : reference(office, "Organization/", 64);
        String prescription = reference(message.path("authorizingPrescription").path(0).path("reference"),
                "MedicationRequest/", 64);

        JsonNode quantity = message.path("quantity").path("value");
        if (!quantity.isNumber() || !quantity.canConvertToExactIntegral() || !quantity.canConvertToInt()
                || quantity.intValue() <= 0) {
            throw new IllegalArgumentException("La quantité remise doit être un entier positif.");
        }
        String billableCode = text(unique(message.path("medicationCodeableConcept").path("coding"),
                "system", "urn:g1:produit").path("code"), 32);
        JsonNode billing = unique(message.path("extension"), "url", "urn:healthnation:facturation");
        JsonNode amount = unique(billing.path("extension"), "url", "totalAmount").path("valueMoney");
        if (!"MAD".equals(amount.path("currency").asText()) || !amount.path("value").isNumber()) {
            throw new IllegalArgumentException("Le montant total facturé en MAD est requis.");
        }
        BigDecimal total = amount.path("value").decimalValue().setScale(2, RoundingMode.UNNECESSARY);
        if (total.signum() < 0 || total.precision() > 12) {
            throw new IllegalArgumentException("Montant total hors limites.");
        }

        String fseId = "FSE-PH-" + UUID.nameUUIDFromBytes(lineId.getBytes(StandardCharsets.UTF_8));
        return new DispensationMessage(new PharmacyDispensationRequest(lineId, fseId, ins, prescription,
                OffsetDateTime.parse(text(message.path("whenHandedOver"), 64)).withOffsetSameInstant(ZoneOffset.UTC).toLocalDate(),
                billableCode, quantity.intValue(), total, officeId, null, inpe));
    }

    private static JsonNode unique(JsonNode nodes, String key, String value) {
        JsonNode found = null;
        for (JsonNode node : nodes) {
            if (value.equals(node.path(key).asText())) {
                if (found != null) {
                    throw new IllegalArgumentException("Champ métier dupliqué.");
                }
                found = node;
            }
        }
        if (found == null) {
            throw new IllegalArgumentException("Champ métier obligatoire absent.");
        }
        return found;
    }

    private static void requireSystem(JsonNode node, String expected) {
        if (!expected.equals(node.path("system").asText())) {
            throw new IllegalArgumentException("Système d’identification inattendu.");
        }
    }

    private static String reference(JsonNode node, String prefix, int maxLength) {
        String value = text(node, prefix.length() + maxLength);
        if (!value.startsWith(prefix) || !value.substring(prefix.length()).matches("[A-Za-z0-9.-]+")) {
            throw new IllegalArgumentException("Référence FHIR invalide.");
        }
        return value.substring(prefix.length());
    }

    private static String text(JsonNode node, int maxLength) {
        if (!node.isTextual() || node.textValue().isBlank() || node.textValue().length() > maxLength) {
            throw new IllegalArgumentException("Identifiant, code ou date obligatoire invalide.");
        }
        return node.textValue();
    }
}
