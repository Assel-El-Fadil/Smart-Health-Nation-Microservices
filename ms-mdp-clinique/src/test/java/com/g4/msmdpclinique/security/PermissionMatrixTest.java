package com.g4.msmdpclinique.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ALLERGY_CREATE;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.COMPOSITION_CREATE;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ENCOUNTER_ASSIGN_DOCTOR;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ENCOUNTER_CREATE;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.ENCOUNTER_UPDATE;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.MEDICATION_REQUEST_CREATE;
import static com.g4.msmdpclinique.security.PermissionMatrix.Operation.OBSERVATION_CREATE;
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
    void onlyADoctorWritesObservations() {
        for (String role : List.of("RECEPTIONNISTE", "MEDECIN", "PHARMACIEN", "PATIENT", "ANALYSTE_CERT")) {
            assertThat(PermissionMatrix.grantingRole(OBSERVATION_CREATE, List.of(role)).isPresent())
                    .as(role).isEqualTo(role.equals("MEDECIN"));
        }
    }

    @Test
    void onlyADoctorWritesReportsPrescriptionsAndAllergies() {
        for (var operation : List.of(COMPOSITION_CREATE, MEDICATION_REQUEST_CREATE, ALLERGY_CREATE)) {
            for (String role : List.of("RECEPTIONNISTE", "MEDECIN", "PHARMACIEN", "PATIENT", "ANALYSTE_CERT")) {
                assertThat(PermissionMatrix.grantingRole(operation, List.of(role)).isPresent())
                        .as(operation + " " + role).isEqualTo(role.equals("MEDECIN"));
            }
        }
    }

    @Test
    void permissionsAreTheUnionOfAllRoles() {
        assertThat(PermissionMatrix.grantingRole(ENCOUNTER_CREATE, List.of("MEDECIN", "RECEPTIONNISTE")))
                .contains("RECEPTIONNISTE");
    }

    @Test
    void receptionAssignsTheDoctorAndOnlyADoctorUpdates() {
        for (String role : List.of("RECEPTIONNISTE", "MEDECIN", "PHARMACIEN", "PATIENT", "ANALYSTE_CERT")) {
            assertThat(PermissionMatrix.grantingRole(ENCOUNTER_ASSIGN_DOCTOR, List.of(role)).isPresent())
                    .as(role).isEqualTo(role.equals("RECEPTIONNISTE"));
            assertThat(PermissionMatrix.grantingRole(ENCOUNTER_UPDATE, List.of(role)).isPresent())
                    .as(role).isEqualTo(role.equals("MEDECIN"));
        }
    }
}
