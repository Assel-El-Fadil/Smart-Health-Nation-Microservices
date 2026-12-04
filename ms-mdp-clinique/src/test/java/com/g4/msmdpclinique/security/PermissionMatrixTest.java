package com.g4.msmdpclinique.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ENCOUNTER_CREATE;
import static org.assertj.core.api.Assertions.assertThat;

class PermissionMatrixTest {

    @Test
    void onlyReceptionMayCreateAnEncounter() {
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of("reception"))).contains("reception");
        for (String role : List.of("medecin", "pharmacien", "patient", "analyste_cert")) {
            assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of(role))).as(role).isEmpty();
        }
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of())).isEmpty();
    }

    @Test
    void permissionsAreTheUnionOfAllRoles() {
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of("medecin", "reception")))
                .contains("reception");
    }

    @Test
    void g1RoleNamesMapToMatrixRoles() {
        assertThat(RoleNormalizer.toMatrixRole("RECEPTIONNISTE")).isEqualTo("reception");
        assertThat(RoleNormalizer.toMatrixRole("RECEPTION")).isNull();
        assertThat(RoleNormalizer.toMatrixRole("SUPER_ADMIN")).isNull();
    }
}
