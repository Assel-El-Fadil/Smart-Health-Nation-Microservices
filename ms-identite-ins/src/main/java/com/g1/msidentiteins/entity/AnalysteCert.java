package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Role data of an {@link Role#ANALYSTE_CERT} account (G1, S3).
 * Shares the primary key of its {@link User} ({@code user_id} = PK and FK to {@code users.id}).
 */
@Entity
@Table(name = "analyste_cert")
public class AnalysteCert {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    /** CERT staff number, unique. */
    @Column(name = "matricule_cert", nullable = false, unique = true, length = 64)
    private String matriculeCert;

    /** CERT team the analyst belongs to. */
    @Enumerated(EnumType.STRING)
    @Column(name = "equipe_affectation", nullable = false, length = 32)
    private EquipeCert equipeAffectation;

    /** Whether the assignment to that team is active. */
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_affectation", nullable = false, length = 16)
    private StatutAffectation statutAffectation;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getMatriculeCert() {
        return matriculeCert;
    }

    public void setMatriculeCert(String matriculeCert) {
        this.matriculeCert = matriculeCert;
    }

    public EquipeCert getEquipeAffectation() {
        return equipeAffectation;
    }

    public void setEquipeAffectation(EquipeCert equipeAffectation) {
        this.equipeAffectation = equipeAffectation;
    }

    public StatutAffectation getStatutAffectation() {
        return statutAffectation;
    }

    public void setStatutAffectation(StatutAffectation statutAffectation) {
        this.statutAffectation = statutAffectation;
    }
}
