package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Consent of a patient under Loi 09-08 (LOT 3), one row per INS: whether their data may be used for
 * care and for training AI models. Read by other services through {@code /api/v1/ins/{ins}/consent};
 * a merged identity answers with the consent of the INS it was merged into.
 */
@Entity
@Table(name = "consent_record")
public class ConsentRecord {

    /** The patient's INS (primary key: one consent per identity). */
    @Id
    @Column(length = 64)
    private String ins;

    /** The patient's data may be used for their care. */
    private boolean careAllowed;

    /** The patient's (pseudonymised) data may be used to train AI models. */
    private boolean aiTrainingAllowed;

    /** Which system recorded this consent. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ConsentSource source = ConsentSource.G1_FALLBACK;

    /** Who made the last change (token subject, or a system name). */
    @Column(length = 80)
    private String updatedBy;

    /** When the consent last changed (UTC). */
    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public String getIns() {
        return ins;
    }

    public void setIns(String ins) {
        this.ins = ins;
    }

    public boolean isCareAllowed() {
        return careAllowed;
    }

    public void setCareAllowed(boolean careAllowed) {
        this.careAllowed = careAllowed;
    }

    public boolean isAiTrainingAllowed() {
        return aiTrainingAllowed;
    }

    public void setAiTrainingAllowed(boolean aiTrainingAllowed) {
        this.aiTrainingAllowed = aiTrainingAllowed;
    }

    public ConsentSource getSource() {
        return source;
    }

    public void setSource(ConsentSource source) {
        this.source = source;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
