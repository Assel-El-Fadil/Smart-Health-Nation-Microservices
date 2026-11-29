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
 * MPI master identity. Shared with LOT 2 (they own POST /ins/match on this table).
 */
@Entity
@Table(name = "patient")
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String ins;

    @Column(length = 16)
    private String cnie;

    @Column(nullable = false, length = 80)
    private String nom;

    @Column(nullable = false, length = 80)
    private String prenom;

    private LocalDate dateNaissance;

    @Column(length = 16)
    private String sexe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private IdentityStatus statut = IdentityStatus.QUALIFIEE;

    @Column(length = 64)
    private String mergedIntoIns;

    @Column(length = 32)
    private String organismeAmo;

    private boolean droitsOuverts;

    private boolean statutAld;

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
