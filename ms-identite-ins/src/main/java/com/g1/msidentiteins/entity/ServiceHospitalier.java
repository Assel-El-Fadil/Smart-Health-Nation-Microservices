package com.g1.msidentiteins.entity;

/**
 * Allowed {@code service_affectation} values for a {@link Role#DECLARANT_HOPITAL} affectation (stored by name).
 */
public enum ServiceHospitalier {
    /** Hospital IT department (direction des systèmes d'information). */
    DSI,
    /** Information security officer. */
    RSSI,
    /** The hospital's own security operations centre. */
    SOC_LOCAL
}
