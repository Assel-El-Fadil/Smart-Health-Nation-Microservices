package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contract of the fse.validee domain event; emitted only by a real outbox adapter (Member 4).
 *
 * <p>Enriched fields (added for the outbox envelope):
 * <ul>
 *   <li>{@code inpe} — practitioner/pharmacist identifier (nullable)</li>
 *   <li>{@code date_soins} — date of dispensation (ISO-8601 date)</li>
 *   <li>{@code montant_total} — invoiced amount</li>
 *   <li>{@code type_fse} — discriminator (e.g. "PHARMACY", "CONSULTATION") for future reuse</li>
 * </ul>
 */
public record FseValidatedEvent(
        @JsonProperty("fse_id") String fseId,
        String ins,
        @JsonProperty("dispensation_id") String dispensationId,
        @JsonProperty("correlation_id") String correlationId,
        /** Nullable: inpe_pharmacien for PHARMACY, inpe_praticien for CONSULTATION. */
        @JsonProperty("inpe") String inpe,
        @JsonProperty("date_soins") LocalDate dateSoins,
        @JsonProperty("montant_total") BigDecimal montantTotal,
        @JsonProperty("type_fse") String typeFse,
        @JsonProperty("base_tnr") BigDecimal baseTnr,
        @JsonProperty("code_ngap") String codeNgap,
        @JsonProperty("actes_ngap") List<String> actesNgap,
        @JsonProperty("part_amo_remboursee") BigDecimal partAmoRemboursee
) {
    public FseValidatedEvent {
        actesNgap = actesNgap == null ? List.of() : List.copyOf(actesNgap);
    }

    public FseValidatedEvent(String fseId, String ins, String dispensationId, String correlationId,
                             String inpe, LocalDate dateSoins, BigDecimal montantTotal, String typeFse,
                             BigDecimal baseTnr, String codeNgap, List<String> actesNgap) {
        this(fseId, ins, dispensationId, correlationId, inpe, dateSoins, montantTotal,
                typeFse, baseTnr, codeNgap, actesNgap, null);
    }

    public FseValidatedEvent(String fseId, String ins, String dispensationId, String correlationId,
                             String inpe, LocalDate dateSoins, BigDecimal montantTotal, String typeFse,
                             BigDecimal baseTnr, String codeNgap) {
        this(fseId, ins, dispensationId, correlationId, inpe, dateSoins, montantTotal, typeFse,
                baseTnr, codeNgap, codeNgap == null ? List.of() : List.of(codeNgap));
    }

    public FseValidatedEvent(String fseId, String ins, String dispensationId, String correlationId,
                             String inpe, LocalDate dateSoins, BigDecimal montantTotal, String typeFse) {
        this(fseId, ins, dispensationId, correlationId, inpe, dateSoins, montantTotal, typeFse, null, null);
    }

    /**
     * Backward-compatible 4-arg constructor used by existing stubs and tests.
     * Sets the enrichment fields to null / "PHARMACY" as appropriate.
     */
    public FseValidatedEvent(String fseId, String ins, String dispensationId, String correlationId) {
        this(fseId, ins, dispensationId, correlationId, null, null, null, "PHARMACY");
    }
}
