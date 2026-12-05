package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Audit trail of identity vigilance (LOT 3): one row per merge of a duplicate INS into another, or per
 * split undoing a merge. Never updated; a split also reads it to know which IPPs to give back.
 */
@Entity
@Table(name = "identity_merge_log")
public class IdentityMergeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Merge or split. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MergeAction action;

    /** The duplicate INS (merged away, or restored by a split). */
    @Column(nullable = false, length = 64)
    private String sourceIns;

    /** The INS that is kept (receives the IPPs on a merge). */
    @Column(nullable = false, length = 64)
    private String targetIns;

    /** Reason given by the operator. */
    @Column(nullable = false, length = 255)
    private String motif;

    /** Who did it (token subject of the RECEPTIONNISTE / AGENT_AMO / AGENT_AGENCE). */
    @Column(nullable = false, length = 80)
    private String acteur;

    /** IPPs moved by a merge, as {@code etablissement|ipp} entries separated by {@code ;}. */
    @Column(length = 1024)
    private String transferredIpps;

    /** When the operation happened (UTC). */
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public MergeAction getAction() {
        return action;
    }

    public void setAction(MergeAction action) {
        this.action = action;
    }

    public String getSourceIns() {
        return sourceIns;
    }

    public void setSourceIns(String sourceIns) {
        this.sourceIns = sourceIns;
    }

    public String getTargetIns() {
        return targetIns;
    }

    public void setTargetIns(String targetIns) {
        this.targetIns = targetIns;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public String getActeur() {
        return acteur;
    }

    public void setActeur(String acteur) {
        this.acteur = acteur;
    }

    public String getTransferredIpps() {
        return transferredIpps;
    }

    public void setTransferredIpps(String transferredIpps) {
        this.transferredIpps = transferredIpps;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
