package com.g5.scribe.dto;
import jakarta.validation.constraints.*;
public record TranscriptionRequest(@NotBlank @Size(max=50000) String text) {}