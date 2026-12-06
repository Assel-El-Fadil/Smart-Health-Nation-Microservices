package com.g1.msfacturationamo.outbox;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full envelope stored in {@code outbox_event.payload} and published to the
 * {@code fse.validee} Kafka topic.
 *
 * <pre>
 * {
 *   "event_id":      "uuid",
 *   "type":          "fse.validee",
 *   "version":       1,
 *   "occurred_at":   "2026-11-29T18:00:00Z",
 *   "fse_id":        "FSE-PH-2026-00417",
 *   "ins":           "INS-MA-2026-77120345",
 *   "dispensation_id": "DISP-2026-00417",
 *   "correlation_id": "...",
 *   "inpe":          "INPE-PH-00881",
 *   "date_soins":    "2026-11-28",
 *   "montant_total": 24.50,
 *   "type_fse":      "PHARMACY"
 * }
 * </pre>
 *
 * This record is intentionally generic so a future "CONSULTATION" type_fse can reuse it.
 */
public record FseValidatedEventEnvelope(
        @JsonProperty("event_id")       UUID    eventId,
        @JsonProperty("type")           String  type,
        @JsonProperty("version")        int     version,
        @JsonProperty("occurred_at")    Instant occurredAt,
        @JsonProperty("fse_id")         String  fseId,
        @JsonProperty("ins")            String  ins,
        @JsonProperty("dispensation_id") String dispensationId,
        @JsonProperty("correlation_id") String  correlationId,
        /** Nullable (not all FSE types have an INPE). */
        @JsonProperty("inpe")           String  inpe,
        @JsonProperty("date_soins")     Object  dateSoins,       // LocalDate – serialised as ISO string
        @JsonProperty("montant_total")  Object  montantTotal,    // BigDecimal
        @JsonProperty("type_fse")       String  typeFse,
        @JsonProperty("base_tnr")       BigDecimal baseTnr,
        @JsonProperty("code_ngap")      String codeNgap,
        @JsonProperty("actes_ngap")     List<String> actesNgap,
        @JsonProperty("part_amo_remboursee") BigDecimal partAmoRemboursee
) {
    public static final String EVENT_TYPE = "fse.validee";
    public static final int    EVENT_VERSION = 1;

    /**
     * Build an envelope from the domain event, assigning a fresh event_id and occurred_at timestamp.
     */
    public static FseValidatedEventEnvelope from(FseValidatedEvent event) {
        return new FseValidatedEventEnvelope(
                UUID.randomUUID(),
                EVENT_TYPE,
                EVENT_VERSION,
                Instant.now(),
                event.fseId(),
                event.ins(),
                event.dispensationId(),
                event.correlationId(),
                event.inpe(),
                event.dateSoins(),
                event.montantTotal(),
                event.typeFse(),
                event.baseTnr(),
                event.codeNgap(),
                event.actesNgap(),
                event.partAmoRemboursee()
        );
    }
}
