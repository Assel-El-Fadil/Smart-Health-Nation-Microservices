package com.g4.msmdpclinique.service;

import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.web.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class PatientInsuranceResolverTest {

    private final MongoOperations mongo = mock(MongoOperations.class);
    private final List<String> calls = new ArrayList<>();

    private PatientInsuranceResolver resolver(HttpStatus status, String body) {
        WebClient client = WebClient.builder()
                .baseUrl("http://identity")
                .exchangeFunction(request -> {
                    calls.add(request.url().getPath());
                    return Mono.just(ClientResponse.create(status)
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                            .body(body)
                            .build());
                })
                .build();
        return new PatientInsuranceResolver(client, mongo);
    }

    private static Patient patient(Patient.Insurance insurance) {
        return new Patient("pat-002", "INS-0000000002", null, true, "Test", "Patient", "F", null, null, null, null,
                null, insurance, List.of(), List.of(), null);
    }

    @Test
    void fillsMissingInsuranceFromThePatientCard() {
        resolver(HttpStatus.OK, """
                {"ins":"INS-0000000002","organisme_amo":"CNOPS","droits_ouverts":true,"statut_ald":true,"x":1}
                """).fillIfMissing(patient(null));

        assertThat(calls).containsExactly("/api/v1/ins/INS-0000000002");
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateFirst(any(Query.class), update.capture(), eq(Patient.class));
        assertThat(update.getValue().getUpdateObject().get("$set", org.bson.Document.class).get("insurance"))
                .isEqualTo(new Patient.Insurance("CNOPS", null, "actif", null, null,
                        new Patient.Ald(true, null, null)));
    }

    @Test
    void doesNotCallIdentityWhenInsuranceIsPresent() {
        resolver(HttpStatus.OK, "{}").fillIfMissing(
                patient(new Patient.Insurance("CNSS", "n", "actif", null, null, null)));

        assertThat(calls).isEmpty();
        verifyNoInteractions(mongo);
    }

    @Test
    void leavesThePatientAloneWhenIdentityHasNothingUsable() {
        resolver(HttpStatus.NOT_FOUND, "{}").fillIfMissing(patient(null));
        resolver(HttpStatus.OK, "{\"organisme_amo\":null,\"droits_ouverts\":false}").fillIfMissing(patient(null));

        verifyNoInteractions(mongo);
    }

    @Test
    void answers503WhenIdentityFails() {
        PatientInsuranceResolver failing = resolver(HttpStatus.INTERNAL_SERVER_ERROR, "{}");

        assertThatThrownBy(() -> failing.fillIfMissing(patient(null)))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(mongo);
    }
}
