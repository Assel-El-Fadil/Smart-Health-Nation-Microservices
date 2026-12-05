package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.MergeAction;
import jakarta.validation.constraints.NotBlank;

/**
 * Merge (default) or split of two identities ({@code POST /api/v1/ins/merge}): the duplicate (source), the
 * identity kept (target) and the reason. RECEPTIONNISTE, AGENT_AMO or AGENT_AGENCE only.
 */
public record MergeRequest(
        @NotBlank @JsonProperty("source_ins") String sourceIns,
        @NotBlank @JsonProperty("target_ins") String targetIns,
        @NotBlank String motif,
        MergeAction action) {

    public MergeAction effectiveAction() {
        return action != null ? action : MergeAction.MERGE;
    }
}
