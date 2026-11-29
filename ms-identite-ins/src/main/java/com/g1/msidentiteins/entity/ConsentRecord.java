package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "consent_record")
public class ConsentRecord {

    @Id
    @Column(length = 64)
    private String ins;

    private boolean careAllowed;

    private boolean aiTrainingAllowed;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ConsentSource source = ConsentSource.G1_FALLBACK;

    @Column(length = 80)
    private String updatedBy;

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
