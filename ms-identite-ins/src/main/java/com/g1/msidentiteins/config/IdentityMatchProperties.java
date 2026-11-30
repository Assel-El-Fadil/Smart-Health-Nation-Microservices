package com.g1.msidentiteins.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Thresholds and limits for probabilistic identity matching ({@code identity.match.*}).
 *
 * <p>All properties can be overridden through environment variables without changing
 * {@code application.yml}, following Spring Boot relaxed binding:
 * {@code IDENTITY_MATCH_CERTAIN}, {@code IDENTITY_MATCH_POSSIBLE},
 * {@code IDENTITY_MATCH_AMBIGUITY_GAP}, {@code IDENTITY_MATCH_MAX_CANDIDATES}.</p>
 *
 * @param certain       minimum score for a unique {@code MATCH_PROBABLE_CERTAIN} decision
 * @param possible      minimum score for a {@code MATCH_POSSIBLE} candidate
 * @param ambiguityGap  maximum score distance between top candidates before declaring ambiguity
 * @param maxCandidates maximum number of repository candidates to score
 */
@Validated
@ConfigurationProperties("identity.match")
public record IdentityMatchProperties(
        @DefaultValue("0.92") @DecimalMin("0.0") @DecimalMax("1.0") double certain,
        @DefaultValue("0.70") @DecimalMin("0.0") @DecimalMax("1.0") double possible,
        @DefaultValue("0.05") @DecimalMin("0.0") @DecimalMax("1.0") double ambiguityGap,
        @DefaultValue("200") @Min(1) @Max(1000) int maxCandidates) {
}
