package com.g5.scribe.dto;
import jakarta.validation.constraints.*;
public record StartScribeJobRequest(@NotBlank @Size(max=100) String patientIns,
 @NotBlank @Size(max=100) String encounterId,@Pattern(regexp="SCRIBE|HOSPITAL_DISCHARGE") String sourceWorkflow) {
 public StartScribeJobRequest(String patientIns,String encounterId){this(patientIns,encounterId,"SCRIBE");}
}