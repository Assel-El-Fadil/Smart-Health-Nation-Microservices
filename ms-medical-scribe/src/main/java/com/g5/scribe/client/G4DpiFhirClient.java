package com.g5.scribe.client;
import com.g5.scribe.dto.ClinicalReport;
public interface G4DpiFhirClient {
 // Internal G5 contract, not a G4 endpoint or FHIR payload.
 void simulatePublication(String jobId,ClinicalReport report);
}