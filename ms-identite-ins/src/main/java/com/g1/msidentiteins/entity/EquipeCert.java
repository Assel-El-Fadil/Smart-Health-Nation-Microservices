package com.g1.msidentiteins.entity;

/**
 * CERT team of an analyst ({@link Role#ANALYSTE_CERT}). Open-ended: add a constant to add a team (stored by name, VARCHAR column, no migration needed).
 */
public enum EquipeCert {
    TRIAGE,
    FORENSIC,
    SUPERVISION_SOC
}
