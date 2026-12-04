package com.g4.msmdpclinique.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.security.CorrelationIdFilter;
import com.g4.msmdpclinique.web.ApiException;
import com.g4.msmdpclinique.web.ErrorCodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * Fills a missing {@code Patient.insurance} from {@code ms-identite-ins}. Its patient card has no
 * beneficiary number, coverage dates or ALD detail, so those stay empty.
 */
@Service
public class PatientInsuranceResolver {

    private static final Logger log = LoggerFactory.getLogger(PatientInsuranceResolver.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final WebClient identity;
    private final MongoOperations mongo;

    public PatientInsuranceResolver(WebClient identityWebClient, MongoOperations mongo) {
        this.identity = identityWebClient;
        this.mongo = mongo;
    }

    /**
     * Leaves the patient untouched if identity does not know the INS or its AMO organisation.
     *
     * @throws ApiException 503 if identity cannot be asked
     */
    public void fillIfMissing(Patient patient) {
        if (patient.insurance() != null) {
            return;
        }
        Optional<Patient.Insurance> insurance = fetchCard(patient.ins()).flatMap(PatientInsuranceResolver::toInsurance);
        if (insurance.isEmpty()) {
            log.warn("No insurance data from ms-identite-ins for patient {}", patient.id());
            return;
        }
        // Only this field, and only if still missing, so a concurrent change is not overwritten.
        mongo.updateFirst(Query.query(where("_id").is(patient.id()).and("insurance").is(null)),
                Update.update("insurance", insurance.get()), Patient.class);
    }

    private Optional<PatientCard> fetchCard(String ins) {
        String correlationId = Optional.ofNullable(MDC.get(CorrelationIdFilter.MDC_KEY))
                .orElseGet(() -> UUID.randomUUID().toString());
        try {
            return identity.get()
                    .uri("/api/v1/ins/{ins}", ins)
                    .header(CorrelationIdFilter.HEADER_NAME, correlationId)
                    .retrieve()
                    .bodyToMono(PatientCard.class)
                    .blockOptional(TIMEOUT);
        } catch (WebClientResponseException.NotFound unknownIns) {
            return Optional.empty();
        } catch (RuntimeException e) {
            log.error("ms-identite-ins patient lookup failed", e);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.SERVICE_UNAVAILABLE,
                    "Service d'identité indisponible. Réessayez plus tard.");
        }
    }

    private static Optional<Patient.Insurance> toInsurance(PatientCard card) {
        String organisme = card.organismeAmo();
        if (organisme == null || organisme.isBlank() || card.droitsOuverts() == null) {
            return Optional.empty();
        }
        return Optional.of(new Patient.Insurance(
                organisme.equals("CNSS") || organisme.equals("CNOPS") ? organisme : "autre",
                null,
                card.droitsOuverts() ? "actif" : "suspendu",
                null,
                null,
                card.statutAld() == null ? null : new Patient.Ald(card.statutAld(), null, null)));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PatientCard(
            @JsonProperty("organisme_amo") String organismeAmo,
            @JsonProperty("droits_ouverts") Boolean droitsOuverts,
            @JsonProperty("statut_ald") Boolean statutAld) {
    }
}
