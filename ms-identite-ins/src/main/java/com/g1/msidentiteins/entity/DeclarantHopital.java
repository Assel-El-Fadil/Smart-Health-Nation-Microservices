package com.g1.msidentiteins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Role data of a {@link Role#DECLARANT_HOPITAL} account (G1, S3): RSSI or hospital IT staff.
 * Établissements: {@link AffectationEtablissement}.
 * Shares the primary key of its {@link User} ({@code user_id} = PK and FK to {@code users.id}).
 */
@Entity
@Table(name = "declarant_hopital")
public class DeclarantHopital {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    /** Professional staff number of the declarant, unique. */
    @Column(name = "matricule_professionnel", nullable = false, unique = true, length = 64)
    private String matriculeProfessionnel;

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

    public String getMatriculeProfessionnel() {
        return matriculeProfessionnel;
    }

    public void setMatriculeProfessionnel(String matriculeProfessionnel) {
        this.matriculeProfessionnel = matriculeProfessionnel;
    }
}
