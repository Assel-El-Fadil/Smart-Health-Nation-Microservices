package com.g4.msmdpclinique.security;

import java.util.Map;

/** G1 role names to permission-matrix roles (conventions.md §3). */
public final class RoleNormalizer {

    private static final Map<String, String> MATRIX_ROLES = Map.of(
            "MEDECIN", "medecin",
            "RECEPTIONNISTE", "reception",
            "PHARMACIEN", "pharmacien",
            "PATIENT", "patient",
            "ANALYSTE_CERT", "analyste_cert");

    private RoleNormalizer() {
    }

    /** @return the matrix role, or {@code null} for a role that has no place in the matrix */
    public static String toMatrixRole(String g1Role) {
        return g1Role == null ? null : MATRIX_ROLES.get(g1Role);
    }
}
