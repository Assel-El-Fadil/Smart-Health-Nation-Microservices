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
 * Role data of an {@link Role#AGENT_AGENCE} account (G1, S1 + S2).
 * Shares the primary key of its {@link User} ({@code user_id} = PK and FK to {@code users.id}).
 */
@Entity
@Table(name = "agent_agence")
public class AgentAgence {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    /** Agency staff number, unique. */
    @Column(name = "matricule_agence", nullable = false, unique = true, length = 64)
    private String matriculeAgence;

    /** Unit the agent works in (one at a time). */
    @Enumerated(EnumType.STRING)
    @Column(name = "unite_affectation", nullable = false, length = 32)
    private UniteAgence uniteAffectation;

    /** Whether the assignment to that unit is active. */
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

    public String getMatriculeAgence() {
        return matriculeAgence;
    }

    public void setMatriculeAgence(String matriculeAgence) {
        this.matriculeAgence = matriculeAgence;
    }

    public UniteAgence getUniteAffectation() {
        return uniteAffectation;
    }

    public void setUniteAffectation(UniteAgence uniteAffectation) {
        this.uniteAffectation = uniteAffectation;
    }

    public StatutAffectation getStatutAffectation() {
        return statutAffectation;
    }

    public void setStatutAffectation(StatutAffectation statutAffectation) {
        this.statutAffectation = statutAffectation;
    }
}
