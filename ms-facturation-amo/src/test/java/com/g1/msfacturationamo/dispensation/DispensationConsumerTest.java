package com.g1.msfacturationamo.dispensation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.HttpIdentityInsClient;
import com.g1.msfacturationamo.service.PostFsePharmacyService;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class DispensationConsumerTest {
    static final String EVENT = """
            {
              "resourceType": "MedicationDispense",
              "identifier": [{"system": "urn:healthnation:pharmacy:dispensation", "value": "dispense-41-1"}],
              "status": "completed",
              "subject": {"identifier": {"system": "urn:ma:ins", "value": "INS-MA-2026-77120345"}},
              "authorizingPrescription": [{"reference": "MedicationRequest/pres-108"}],
              "performer": [{
                "actor": {"reference": "Practitioner/INPE000000087"},
                "onBehalfOf": {"reference": "Organization/PHARM-TET-012"}
              }],
              "whenHandedOver": "2026-12-12T10:15:00Z",
              "quantity": {"value": 30},
              "medicationCodeableConcept": {"coding": [
                {"system": "http://www.whocc.no/atc", "code": "C08CA01"},
                {"system": "urn:g1:produit", "code": "PHARM-300"}
              ]},
              "extension": [{
                "url": "urn:healthnation:facturation",
                "extension": [{"url": "totalAmount", "valueMoney": {"value": 375.00, "currency": "MAD"}}]
              }]
            }
            """;

    @Test
    void mapsTheAgreedContractWithStableKeysOnReplay() {
        var billing = mock(PostFsePharmacyService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var consumer = new DispensationConsumer(new ObjectMapper(), factory.getValidator(),
                    mock(DispensationMachineClient.class), mock(HttpIdentityInsClient.class), billing);
            consumer.onMessage(EVENT);
            consumer.onMessage(EVENT);
        }

        var requests = ArgumentCaptor.forClass(PharmacyDispensationRequest.class);
        verify(billing, times(2)).submitFromKafka(requests.capture(), any());
        assertThat(requests.getAllValues().get(0)).isEqualTo(requests.getAllValues().get(1));
        var request = requests.getValue();
        assertThat(request.dispensationId()).isEqualTo("dispense-41-1");
        assertThat(request.prescriptionReference()).isEqualTo("pres-108");
        assertThat(request.codeProduit()).isEqualTo("PHARM-300");
        assertThat(request.quantite()).isEqualTo(30);
        assertThat(request.montantFacture()).isEqualByComparingTo("375.00");
        assertThat(request.inpePharmacien()).isEqualTo("INPE000000087");
    }

    @Test
    void refusesIncompleteOrInvalidMessagesBeforeAnyMachineOrBillingCall() {
        var billing = mock(PostFsePharmacyService.class);
        var machine = mock(DispensationMachineClient.class);
        var identity = mock(HttpIdentityInsClient.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var consumer = new DispensationConsumer(new ObjectMapper(), factory.getValidator(), machine, identity, billing);
            for (String invalid : new String[]{ "", "null", EVENT.replace("MAD", "EUR"),
                    EVENT.replace("urn:g1:produit", "urn:internal"), EVENT.replace("375.00", "375.001"),
                    EVENT.replace("value\": 30", "value\": 30.5"), EVENT.replace("urn:ma:ins", "urn:other"),
                    EVENT.replace("completed", "cancelled") }) {
                assertThatThrownBy(() -> consumer.onMessage(invalid)).isInstanceOf(IllegalArgumentException.class);
            }
        }
        verifyNoInteractions(billing, machine, identity);
    }
}
