package com.g5.scribe.dto;
import jakarta.validation.constraints.NotNull;
public record PresentationRequest(@NotNull ReportTemplate template) {}