package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "dgsn_citizen")
public class DgsnCitizen {

    @Id
    @Column(length = 16)
    private String cnie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DgsnVerificationStatus status;

    @Column(length = 80)
    private String nom;

    @Column(length = 80)
    private String prenom;

    private LocalDate dateNaissance;

    @Column(length = 16)
    private String sexe;

    public String getCnie() {
        return cnie;
    }

    public void setCnie(String cnie) {
        this.cnie = cnie;
    }

    public DgsnVerificationStatus getStatus() {
        return status;
    }

    public void setStatus(DgsnVerificationStatus status) {
        this.status = status;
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
}
