package com.g1.msfacturationamo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "fse_consultation")
public class FseConsultation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fse_id", nullable = false, unique = true, length = 64)
    private String fseId;

    @Column(name = "consultation_id", nullable = false, length = 64)
    private String consultationId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "source_system", nullable = false, length = 32)
    private String sourceSystem;

    @Column(name = "ins", nullable = false, length = 64)
    private String ins;

    @Column(name = "encounter_id", length = 64)
    private String encounterId;

    @Column(name = "date_consultation", nullable = false)
    private LocalDate dateConsultation;

    @Column(name = "code_ngap", nullable = false, length = 32)
    private String codeNgap;

    @Column(name = "montant_facture", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantFacture;

    @Column(name = "establishment_code", length = 64)
    private String establishmentCode;

    @Column(name = "organisme_amo", length = 32)
    private String organismeAmo;

    @Column(name = "inpe_praticien", nullable = false, length = 32)
    private String inpePraticien;

    @Column(name = "statut_fse", nullable = false, length = 24)
    private String statutFse;

    @Column(name = "statut_liquidation", length = 32)
    private String statutLiquidation;

    @Column(name = "error_code", length = 32)
    private String errorCode;

    @Column(name = "liquidation_id", length = 64)
    private String liquidationId;

    @Column(name = "base_tnr", precision = 12, scale = 2)
    private BigDecimal baseTnr;

    @Column(name = "taux_amo_applique", precision = 6, scale = 4)
    private BigDecimal tauxAmoApplique;

    @Column(name = "part_amo_remboursee", precision = 12, scale = 2)
    private BigDecimal partAmoRemboursee;

    @Column(name = "reste_a_charge", precision = 12, scale = 2)
    private BigDecimal resteACharge;

    @Column(name = "mode", nullable = false, length = 16)
    private String mode;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = OffsetDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getFseId() {
        return fseId;
    }

    public void setFseId(String fseId) {
        this.fseId = fseId;
    }

    public String getConsultationId() {
        return consultationId;
    }

    public void setConsultationId(String consultationId) {
        this.consultationId = consultationId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public void setPayloadHash(String payloadHash) {
        this.payloadHash = payloadHash;
    }

    public String getSourceSystem() {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem) {
        this.sourceSystem = sourceSystem;
    }

    public String getIns() {
        return ins;
    }

    public void setIns(String ins) {
        this.ins = ins;
    }

    public String getEncounterId() {
        return encounterId;
    }

    public void setEncounterId(String encounterId) {
        this.encounterId = encounterId;
    }

    public LocalDate getDateConsultation() {
        return dateConsultation;
    }

    public void setDateConsultation(LocalDate dateConsultation) {
        this.dateConsultation = dateConsultation;
    }

    public String getCodeNgap() {
        return codeNgap;
    }

    public void setCodeNgap(String codeNgap) {
        this.codeNgap = codeNgap;
    }

    public BigDecimal getMontantFacture() {
        return montantFacture;
    }

    public void setMontantFacture(BigDecimal montantFacture) {
        this.montantFacture = montantFacture;
    }

    public String getEstablishmentCode() {
        return establishmentCode;
    }

    public void setEstablishmentCode(String establishmentCode) {
        this.establishmentCode = establishmentCode;
    }

    public String getOrganismeAmo() {
        return organismeAmo;
    }

    public void setOrganismeAmo(String organismeAmo) {
        this.organismeAmo = organismeAmo;
    }

    public String getInpePraticien() {
        return inpePraticien;
    }

    public void setInpePraticien(String inpePraticien) {
        this.inpePraticien = inpePraticien;
    }

    public String getStatutFse() {
        return statutFse;
    }

    public void setStatutFse(String statutFse) {
        this.statutFse = statutFse;
    }

    public String getStatutLiquidation() {
        return statutLiquidation;
    }

    public void setStatutLiquidation(String statutLiquidation) {
        this.statutLiquidation = statutLiquidation;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getLiquidationId() {
        return liquidationId;
    }

    public void setLiquidationId(String liquidationId) {
        this.liquidationId = liquidationId;
    }

    public BigDecimal getBaseTnr() {
        return baseTnr;
    }

    public void setBaseTnr(BigDecimal baseTnr) {
        this.baseTnr = baseTnr;
    }

    public BigDecimal getTauxAmoApplique() {
        return tauxAmoApplique;
    }

    public void setTauxAmoApplique(BigDecimal tauxAmoApplique) {
        this.tauxAmoApplique = tauxAmoApplique;
    }

    public BigDecimal getPartAmoRemboursee() {
        return partAmoRemboursee;
    }

    public void setPartAmoRemboursee(BigDecimal partAmoRemboursee) {
        this.partAmoRemboursee = partAmoRemboursee;
    }

    public BigDecimal getResteACharge() {
        return resteACharge;
    }

    public void setResteACharge(BigDecimal resteACharge) {
        this.resteACharge = resteACharge;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
