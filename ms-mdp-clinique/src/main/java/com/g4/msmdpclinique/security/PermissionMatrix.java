package com.g4.msmdpclinique.security;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** DPI_Reference.md §4.3, limited to the operations implemented so far. */
public final class PermissionMatrix {

    public enum Operation {
        ENCOUNTER_CREATE,
        /** PATCH Encounter, doctor association only. */
        ENCOUNTER_ASSIGN_DOCTOR,
        /**
         * PATCH Encounter, status and period.end; also limited to the assigned doctor.
         */
        ENCOUNTER_UPDATE,
        /** POST Observation; also limited to the assigned doctor. */
        OBSERVATION_CREATE,
        /** POST Composition; also limited to the assigned doctor. */
        COMPOSITION_CREATE,
        /** POST MedicationRequest; also limited to the assigned doctor. */
        MEDICATION_REQUEST_CREATE,
        /** POST AllergyIntolerance; also limited to a doctor who has seen the patient. */
        ALLERGY_CREATE,
        /** GET /files/{storage_key} MinIO streaming. */
        FILES_READ
    }

    private static final Map<Operation, Set<String>> GRANTS = Map.of(
            Operation.ENCOUNTER_CREATE, Set.of("RECEPTIONNISTE"),
            Operation.ENCOUNTER_ASSIGN_DOCTOR, Set.of("RECEPTIONNISTE"),
            Operation.ENCOUNTER_UPDATE, Set.of("MEDECIN"),
            Operation.OBSERVATION_CREATE, Set.of("MEDECIN"),
            Operation.COMPOSITION_CREATE, Set.of("MEDECIN"),
            Operation.MEDICATION_REQUEST_CREATE, Set.of("MEDECIN"),
            Operation.ALLERGY_CREATE, Set.of("MEDECIN"),
            Operation.FILES_READ, Set.of("MEDECIN", "PATIENT"));

    private PermissionMatrix() {
    }

    /**
     * Union over all the caller's roles; returns the role that grants the
     * operation, if any.
     */
    public static Optional<String> grantingRole(Operation operation, Collection<String> matrixRoles) {
        Set<String> allowed = GRANTS.getOrDefault(operation, Set.of());
        return matrixRoles.stream().filter(allowed::contains).findFirst();
    }
}
