package com.g1.msidentiteins.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Login account, common to every role. A patient's identity itself stays in the LOT 3 MPI
 * ({@link Patient}); a PATIENT account is linked to it by {@link ComptePatient}. Role-specific data lives in a separate table sharing
 * this primary key (composition, not JPA inheritance); roles without extra data are just this row.
 * <p>
 * {@code id} is the account's unique identifier, meant to be carried in tokens and creation
 * notifications. One account per person (identified by its {@link #cin}), with one or more roles
 * ({@code user_roles}). SUPER_ADMIN accounts are administrator-only accounts (no other role).
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Family name. */
    @Column(nullable = false, length = 80)
    private String nom;

    /** First name. */
    @Column(nullable = false, length = 80)
    private String prenom;

    /** CIN (CNIE), stored upper case: the login identifier (CIN + one-time password). Null only before V6. */
    @Column(unique = true, length = 16)
    private String cin;

    /** Contact e-mail (where the one-time password is sent), stored lower case; SUPER_ADMIN login identifier. */
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** SUPER_ADMIN accounts only (e-mail + password login); null for everyone else (OTP login). */
    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    /** Phone number in international form (e.g. +212612345678); optional, meant for SMS one-time passwords later. */
    @Column(length = 32)
    private String telephone;

    /** The account's roles ({@code user_roles}). Loaded with the account. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private Set<Role> roles = new HashSet<>();

    /** ACTIF, or INACTIF once deactivated (soft delete: an inactive account cannot log in). */
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_compte", nullable = false, length = 16)
    private StatutCompte statutCompte = StatutCompte.ACTIF;

    /** Creation time (UTC), set automatically. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Last modification time (UTC), set automatically. */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Who created the account: token subject of the caller, or {@code system} (bootstrap). */
    @Column(name = "created_by", length = 128, updatable = false)
    private String createdBy;

    /** Who changed the account last (same convention as {@link #createdBy}). */
    @Column(name = "updated_by", length = 128)
    private String updatedBy;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getCin() {
        return cin;
    }

    public void setCin(String cin) {
        this.cin = cin;
    }

    /** The account's roles (read-only view; use {@link #addRole} / {@link #removeRole}). */
    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    /** Roles in declaration order, e.g. for tokens and responses (not a bean getter on purpose). */
    public List<Role> rolesInOrder() {
        return roles.isEmpty() ? List.of() : List.copyOf(EnumSet.copyOf(roles));
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public void addRole(Role role) {
        roles.add(role);
    }

    public void removeRole(Role role) {
        roles.remove(role);
    }

    public StatutCompte getStatutCompte() {
        return statutCompte;
    }

    public void setStatutCompte(StatutCompte statutCompte) {
        this.statutCompte = statutCompte;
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

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
