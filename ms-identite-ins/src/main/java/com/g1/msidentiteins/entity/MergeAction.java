package com.g1.msidentiteins.entity;

/** Kind of identity vigilance operation recorded in {@link IdentityMergeLog}. */
public enum MergeAction {
    /** A duplicate INS was merged into another (its IPPs moved, its status set to FUSIONNEE). */
    MERGE,
    /** A previous merge was undone (IPPs given back, the duplicate restored). */
    SPLIT
}
