package com.g1.msidentiteins.entity;

/**
 * CERT team of an analyst ({@link Role#ANALYSTE_CERT}). Open-ended: add a constant to add a team (stored by name, VARCHAR column, no migration needed).
 */
public enum EquipeCert {
    /** First analysis and qualification of incoming incidents. */
    TRIAGE,
    /** In-depth technical investigation. */
    FORENSIC,
    /** Monitoring in the shared security operations centre. */
    SUPERVISION_SOC
}
