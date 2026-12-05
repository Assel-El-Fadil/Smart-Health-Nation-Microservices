package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Role data of a {@link Role#PATIENT} account: the link between the login account ({@link User},
 * CIN + one-time password like every other role) and the patient's MPI identity ({@link Patient}).
 * Shares the primary key of its {@link User} ({@code user_id} = PK and FK to {@code users.id}); one
 * MPI identity has at most one account. The token's {@code ins} claim is read through this link.
 */
@Entity
@Table(name = "compte_patient")
public class ComptePatient {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    /** The MPI identity this account logs in as (set at creation, never changed by a request). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, unique = true, updatable = false)
    private Patient patient;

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

    public Patient getPatient() {
        return patient;
    }

    public void setPatient(Patient patient) {
        this.patient = patient;
    }
}
