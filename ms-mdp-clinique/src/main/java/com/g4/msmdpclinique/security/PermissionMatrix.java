package com.g4.msmdpclinique.security;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** DPI_Reference.md §4.3, limited to the operations implemented so far. */
public final class PermissionMatrix {

    public enum Operation {
        ENCOUNTER_CREATE
    }

    private static final Map<Operation, Set<String>> GRANTS = Map.of(
            Operation.ENCOUNTER_CREATE, Set.of("RECEPTIONNISTE"));

    private PermissionMatrix() {
    }

    /** Union over all the caller's roles; returns the role that grants the operation, if any. */
    public static Optional<String> grantingRole(Operation operation, Collection<String> matrixRoles) {
        Set<String> allowed = GRANTS.getOrDefault(operation, Set.of());
        return matrixRoles.stream().filter(allowed::contains).findFirst();
    }
}
