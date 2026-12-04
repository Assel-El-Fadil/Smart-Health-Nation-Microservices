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

import java.time.LocalDate;

/**
 * Role data of a {@link Role#MEMBRE_COMITE_CERT} account (G1, S2). Mandate end must not precede its start
 * (DB check constraint + service validation).
 * Shares the primary key of its {@link User} ({@code user_id} = PK and FK to {@code users.id}).
 */
@Entity
@Table(name = "membre_comite_certification")
public class MembreComiteCertification {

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

    /** Role on the committee (e.g. Présidente, rapporteur). */
    @Column(name = "qualite", nullable = false, length = 120)
    private String qualite;

    /** Start of the mandate. */
    @Column(name = "date_debut_mandat", nullable = false)
    private LocalDate dateDebutMandat;

    /** End of the mandate; null while open. Never before the start (also a database CHECK). */
    @Column(name = "date_fin_mandat")
    private LocalDate dateFinMandat;

    /** Whether the nomination is active (INACTIVE once the mandate ended). */
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_nomination", nullable = false, length = 16)
    private StatutAffectation statutNomination;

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

    public String getQualite() {
        return qualite;
    }

    public void setQualite(String qualite) {
        this.qualite = qualite;
    }

    public LocalDate getDateDebutMandat() {
        return dateDebutMandat;
    }

    public void setDateDebutMandat(LocalDate dateDebutMandat) {
        this.dateDebutMandat = dateDebutMandat;
    }

    public LocalDate getDateFinMandat() {
        return dateFinMandat;
    }

    public void setDateFinMandat(LocalDate dateFinMandat) {
        this.dateFinMandat = dateFinMandat;
    }

    public StatutAffectation getStatutNomination() {
        return statutNomination;
    }

    public void setStatutNomination(StatutAffectation statutNomination) {
        this.statutNomination = statutNomination;
    }
}
