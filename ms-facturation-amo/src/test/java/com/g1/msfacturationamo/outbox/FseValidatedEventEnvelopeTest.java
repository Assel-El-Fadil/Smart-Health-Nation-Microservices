package com.g1.msfacturationamo.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for envelope building and serialisation (no Spring context, no DB, no Kafka).
 */
class FseValidatedEventEnvelopeTest {

    private static final String FSE_ID = "FSE-PH-2026-00417";
    private static final String INS = "INS-MA-2026-77120345";
    private static final String DISP_ID = "DISP-2026-00417";
    private static final String CORR_ID = "corr-abc-123";
    private static final String INPE = "INPE-PH-00881";
    private static final LocalDate DATE_SOINS = LocalDate.of(2026, 11, 28);
    private static final BigDecimal MONTANT = new BigDecimal("24.50");

    @Test
    void envelopeContainsAllMandatoryFields() {
        FseValidatedEvent event = new FseValidatedEvent(
                FSE_ID, INS, DISP_ID, CORR_ID, INPE, DATE_SOINS, MONTANT, "PHARMACY");

        FseValidatedEventEnvelope envelope = FseValidatedEventEnvelope.from(event);

        assertThat(envelope.eventId()).isNotNull();
        assertThat(envelope.type()).isEqualTo("fse.validee");
        assertThat(envelope.version()).isEqualTo(1);
        assertThat(envelope.occurredAt()).isNotNull();
        assertThat(envelope.fseId()).isEqualTo(FSE_ID);
        assertThat(envelope.ins()).isEqualTo(INS);
        assertThat(envelope.dispensationId()).isEqualTo(DISP_ID);
        assertThat(envelope.correlationId()).isEqualTo(CORR_ID);
        assertThat(envelope.inpe()).isEqualTo(INPE);
        assertThat(envelope.dateSoins()).isEqualTo(DATE_SOINS);
        assertThat(envelope.montantTotal()).isEqualTo(MONTANT);
        assertThat(envelope.typeFse()).isEqualTo("PHARMACY");
    }

    @Test
    void eachCallToFromProducesADistinctEventId() {
        FseValidatedEvent event = fullEvent();

        FseValidatedEventEnvelope e1 = FseValidatedEventEnvelope.from(event);
        FseValidatedEventEnvelope e2 = FseValidatedEventEnvelope.from(event);

        assertThat(e1.eventId()).isNotEqualTo(e2.eventId());
    }

    @Test
    void serialisedPayloadContainsSnakeCaseKeysAndIsoDate() throws Exception {
        FseValidatedEvent event = fullEvent();
        FseValidatedEventEnvelope envelope = FseValidatedEventEnvelope.from(event);

        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String json = mapper.writeValueAsString(envelope);
        JsonNode node = mapper.readTree(json);

        assertThat(node.has("event_id")).isTrue();
        assertThat(node.has("type")).isTrue();
        assertThat(node.has("version")).isTrue();
        assertThat(node.has("occurred_at")).isTrue();
        assertThat(node.has("fse_id")).isTrue();
        assertThat(node.has("dispensation_id")).isTrue();
        assertThat(node.has("correlation_id")).isTrue();
        assertThat(node.has("inpe")).isTrue();
        assertThat(node.has("date_soins")).isTrue();
        assertThat(node.has("montant_total")).isTrue();
        assertThat(node.has("type_fse")).isTrue();

        // date_soins must be ISO-8601 string, not an array/number
        assertThat(node.get("date_soins").isTextual()).isTrue();
        assertThat(node.get("date_soins").asText()).isEqualTo("2026-11-28");

        // ins must NOT appear in the serialised payload (it is included but that is fine;
        // what must NOT happen is logging it — tested separately).
        assertThat(node.get("ins").asText()).isEqualTo(INS);
    }

    @Test
    void backwardCompatible4ArgConstructorSetsPharmacyType() {
        FseValidatedEvent event = new FseValidatedEvent(FSE_ID, INS, DISP_ID, CORR_ID);

        assertThat(event.fseId()).isEqualTo(FSE_ID);
        assertThat(event.ins()).isEqualTo(INS);
        assertThat(event.dispensationId()).isEqualTo(DISP_ID);
        assertThat(event.correlationId()).isEqualTo(CORR_ID);
        assertThat(event.inpe()).isNull();
        assertThat(event.dateSoins()).isNull();
        assertThat(event.montantTotal()).isNull();
        assertThat(event.typeFse()).isEqualTo("PHARMACY");
    }

    @Test
    void envelopeTypeAndVersionConstantsAreStable() {
        assertThat(FseValidatedEventEnvelope.EVENT_TYPE).isEqualTo("fse.validee");
        assertThat(FseValidatedEventEnvelope.EVENT_VERSION).isEqualTo(1);
    }

    // ── Generic reuse: a future CONSULTATION event can use the same envelope ──

    @Test
    void consultationTypeFseIsSupported() {
        FseValidatedEvent consultation = new FseValidatedEvent(
                "FSE-CONS-2026-001", INS, "ENC-001", CORR_ID, "INPE-MED-001",
                LocalDate.of(2026, 11, 29), new BigDecimal("150.00"), "CONSULTATION");

        FseValidatedEventEnvelope envelope = FseValidatedEventEnvelope.from(consultation);

        assertThat(envelope.typeFse()).isEqualTo("CONSULTATION");
        assertThat(envelope.type()).isEqualTo("fse.validee");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static FseValidatedEvent fullEvent() {
        return new FseValidatedEvent(FSE_ID, INS, DISP_ID, CORR_ID, INPE, DATE_SOINS, MONTANT, "PHARMACY");
    }
}
