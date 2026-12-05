package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;

import java.util.EnumSet;
import java.util.Set;

/** Which roles have a role table, and the établissement affectation rule of each role. */
public final class AccountRoles {

    /** Roles with their own table (shared primary key with {@code users}). */
    public static final Set<Role> WITH_ROLE_TABLE = EnumSet.of(
            Role.AGENT_AGENCE, Role.MEMBRE_COMITE_CERT, Role.ANALYSTE_CERT, Role.MEDECIN, Role.DECLARANT_HOPITAL,
            Role.PHARMACIEN);

    /** Plain {@code users} accounts handled by {@link CompteSimpleService}. */
    public static final Set<Role> SIMPLE = EnumSet.of(
            Role.CHERCHEUR, Role.COMITE_RECHERCHE, Role.AGENT_AMO, Role.ADMIN_PHARMACIE, Role.ANALYSTE_FRAUDE);

    /** Not stored in {@code users}: patients are identified by the INS (LOT 3 MPI). */
    public static final Set<Role> OUTSIDE_USERS = EnumSet.of(Role.PATIENT);

    public enum AffectationPolicy {
        /** Any number of affectations, free-text service (MEDECIN). */
        MULTIPLE_FREE_SERVICE,
        /** Any number of affectations, service in DSI / RSSI / SOC_LOCAL (DECLARANT_HOPITAL). */
        MULTIPLE_HOSPITAL_SERVICE,
        /** At most one ACTIVE affectation, optional service (RECEPTIONNISTE). */
        SINGLE_ACTIVE,
        /** No affectation allowed. */
        FORBIDDEN
    }

    private AccountRoles() {
    }

    public static AffectationPolicy affectationPolicy(Role role) {
        return switch (role) {
            case MEDECIN -> AffectationPolicy.MULTIPLE_FREE_SERVICE;
            case DECLARANT_HOPITAL -> AffectationPolicy.MULTIPLE_HOSPITAL_SERVICE;
            case RECEPTIONNISTE -> AffectationPolicy.SINGLE_ACTIVE;
            default -> AffectationPolicy.FORBIDDEN;
        };
    }
}
