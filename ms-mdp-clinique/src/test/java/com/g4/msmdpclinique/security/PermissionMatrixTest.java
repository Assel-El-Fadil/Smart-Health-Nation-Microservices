package com.g4.msmdpclinique.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ENCOUNTER_CREATE;
import static org.assertj.core.api.Assertions.assertThat;

class PermissionMatrixTest {

    @Test
    void onlyReceptionMayCreateAnEncounter() {
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of("RECEPTIONNISTE")))
                .contains("RECEPTIONNISTE");
        for (String role : List.of("MEDECIN", "PHARMACIEN", "PATIENT", "ANALYSTE_CERT")) {
            assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of(role))).as(role).isEmpty();
        }
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of())).isEmpty();
    }

    @Test
    void permissionsAreTheUnionOfAllRoles() {
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of("MEDECIN", "RECEPTIONNISTE")))
                .contains("RECEPTIONNISTE");
    }
}
