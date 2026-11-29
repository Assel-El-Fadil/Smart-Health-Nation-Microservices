package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.MergeAction;

import java.time.Instant;
import java.util.List;

public record MergeResponse(
        MergeAction action,
        @JsonProperty("source_ins") String sourceIns,
        @JsonProperty("target_ins") String targetIns,
        @JsonProperty("source_status") IdentityStatus sourceStatus,
        @JsonProperty("redirect_to_ins") String redirectToIns,
        @JsonProperty("transferred_ipps") List<IppRef> transferredIpps,
        boolean idempotent,
        String motif,
        String acteur,
        Instant timestamp) {
}
