package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Master identity of the MPI (master patient index): one row per national health identity (INS).
 * A patient who logs in has a separate login account ({@link User} with the PATIENT role) linked to
 * this identity by {@link ComptePatient}. Used by LOT 2 (identity matching,
 * {@code POST /api/v1/ins/match}) and LOT 3 (patient card, consent, merge / split).
 */
@Entity
@Table(name = "patient")
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The INS (identifiant national de santé), unique: the identifier other services exchange. */
    @Column(nullable = false, unique = true, length = 64)
    private String ins;

    /** CNIE (national ID card) number; null for provisional identities. */
    @Column(length = 16)
    private String cnie;

    /** Family name. */
    @Column(nullable = false, length = 80)
    private String nom;

    /** First name. */
    @Column(nullable = false, length = 80)
    private String prenom;

    /** Date of birth. */
    private LocalDate dateNaissance;

    /** Sex ({@code M} / {@code F}). */
    @Column(length = 16)
    private String sexe;

    /** Trust level of the identity, see {@link IdentityStatus}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private IdentityStatus statut = IdentityStatus.QUALIFIEE;

    /** For a FUSIONNEE identity: the INS it was merged into. */
    @Column(length = 64)
    private String mergedIntoIns;

    /** Health insurance body (AMO): CNSS or CNOPS. */
    @Column(length = 32)
    private String organismeAmo;

    /** Insurance rights are open (the patient is covered today). */
    private boolean droitsOuverts;

    /** Long-term illness status (ALD, affection de longue durée): higher reimbursement. */
    private boolean statutAld;

    /** Hospital numbers (IPP) linked to this identity. */
    @OneToMany(mappedBy = "patient")
    private List<LocalIdentifier> localIdentifiers = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public String getIns() {
        return ins;
    }

    public void setIns(String ins) {
        this.ins = ins;
    }

    public String getCnie() {
        return cnie;
    }

    public void setCnie(String cnie) {
        this.cnie = cnie;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public LocalDate getDateNaissance() {
        return dateNaissance;
    }

    public void setDateNaissance(LocalDate dateNaissance) {
        this.dateNaissance = dateNaissance;
    }

    public String getSexe() {
        return sexe;
    }

    public void setSexe(String sexe) {
        this.sexe = sexe;
    }

    public IdentityStatus getStatut() {
        return statut;
    }

    public void setStatut(IdentityStatus statut) {
        this.statut = statut;
    }

    public String getMergedIntoIns() {
        return mergedIntoIns;
    }

    public void setMergedIntoIns(String mergedIntoIns) {
        this.mergedIntoIns = mergedIntoIns;
    }

    public String getOrganismeAmo() {
        return organismeAmo;
    }

    public void setOrganismeAmo(String organismeAmo) {
        this.organismeAmo = organismeAmo;
    }

    public boolean isDroitsOuverts() {
        return droitsOuverts;
    }

    public void setDroitsOuverts(boolean droitsOuverts) {
        this.droitsOuverts = droitsOuverts;
    }

    public boolean isStatutAld() {
        return statutAld;
    }

    public void setStatutAld(boolean statutAld) {
        this.statutAld = statutAld;
    }

    public List<LocalIdentifier> getLocalIdentifiers() {
        return localIdentifiers;
    }
}
