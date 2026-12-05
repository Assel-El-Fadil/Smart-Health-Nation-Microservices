package com.g1.msfacturationamo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Persisted pharmacy dispensation. Mirrors Flyway V1 one-to-one; no patient identity data
 * (name, CNIE, IPP) is stored here. Amounts and liquidation fields stay nullable until a real
 * {@code LiquidationPort} is supplied by the owning team.
 */
@Entity
@Table(name = "fse_pharmacy")
public class FsePharmacy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "fse_id", nullable = false, unique = true, length = 64)
    private String fseId;

    @Column(name = "dispensation_id", nullable = false, length = 64)
    private String dispensationId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    /** SHA-256 of the canonical payload. CHAR(64) in PostgreSQL, hence the explicit JDBC type. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "source_system", nullable = false, length = 32)
    private String sourceSystem;

    @Column(name = "ins", nullable = false, length = 64)
    private String ins;

    @Column(name = "prescription_reference", nullable = false, length = 64)
    private String prescriptionReference;

    @Column(name = "date_dispensation", nullable = false)
    private LocalDate dateDispensation;

    @Column(name = "code_produit", nullable = false, length = 32)
    private String codeProduit;

    @Column(name = "quantite", nullable = false)
    private int quantite;

    @Column(name = "montant_facture", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantFacture;

    @Column(name = "establishment_code", length = 64)
    private String establishmentCode;

    @Column(name = "organisme_amo", length = 32)
    private String organismeAmo;

    @Column(name = "inpe_pharmacien", length = 32)
    private String inpePharmacien;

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
    private BigDecimal partAmoRembourse;

    @Column(name = "reste_a_charge", precision = 12, scale = 2)
    private BigDecimal resteACharge;

    @Column(name = "mode", nullable = false, length = 16)
    private String mode;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    /** TIMESTAMPTZ: an offset-aware JDBC type is required for ddl-auto=validate on PostgreSQL. */
    @JdbcTypeCode(SqlTypes.TIMESTAMP_WITH_TIMEZONE)
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** TIMESTAMPTZ: an offset-aware JDBC type is required for ddl-auto=validate on PostgreSQL. */
    @JdbcTypeCode(SqlTypes.TIMESTAMP_WITH_TIMEZONE)
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public FsePharmacy() {
        // JPA
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFseId() {
        return fseId;
    }

    public void setFseId(String fseId) {
        this.fseId = fseId;
    }

    public String getDispensationId() {
        return dispensationId;
    }

    public void setDispensationId(String dispensationId) {
        this.dispensationId = dispensationId;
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

    public String getPrescriptionReference() {
        return prescriptionReference;
    }

    public void setPrescriptionReference(String prescriptionReference) {
        this.prescriptionReference = prescriptionReference;
    }

    public LocalDate getDateDispensation() {
        return dateDispensation;
    }

    public void setDateDispensation(LocalDate dateDispensation) {
        this.dateDispensation = dateDispensation;
    }

    public String getCodeProduit() {
        return codeProduit;
    }

    public void setCodeProduit(String codeProduit) {
        this.codeProduit = codeProduit;
    }

    public int getQuantite() {
        return quantite;
    }

    public void setQuantite(int quantite) {
        this.quantite = quantite;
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

    public String getInpePharmacien() {
        return inpePharmacien;
    }

    public void setInpePharmacien(String inpePharmacien) {
        this.inpePharmacien = inpePharmacien;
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

    public BigDecimal getPartAmoRembourse() {
        return partAmoRembourse;
    }

    public void setPartAmoRembourse(BigDecimal partAmoRembourse) {
        this.partAmoRembourse = partAmoRembourse;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
