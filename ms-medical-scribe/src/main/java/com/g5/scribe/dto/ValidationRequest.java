package com.g5.scribe.dto;
import jakarta.validation.constraints.AssertTrue;
public record ValidationRequest(@AssertTrue(message="Confirmation medicale explicite obligatoire") boolean confirmed) {}