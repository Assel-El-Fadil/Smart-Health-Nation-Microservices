package com.g5.scribe.dto;
import jakarta.validation.constraints.AssertTrue;
public record RecordingAuthorizationRequest(@AssertTrue boolean confirmed) {}