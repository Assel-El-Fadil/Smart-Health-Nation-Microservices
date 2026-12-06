package com.g5.scribe.dto;
import com.g5.scribe.domain.ScribeJobStatus;
import java.time.Instant;
import java.util.List;
public record JobResponse(String id,String patientIns,String encounterId,String doctorInpe,
 ScribeJobStatus status,String transcription,ClinicalReport draft,Instant createdAt,
 String validatedBy,Instant validatedAt,Instant expiresAt,boolean expired,boolean simulated,
 String aiMode,String lastError,String errorCode,Integer errorHttpStatus,Instant updatedAt,
 Instant recordingAuthorizedAt,String sourceWorkflow,String revisionOf,List<ChangeEvent> history,ConsultationContext consultation,long version,ReportTemplate reportTemplate,Instant fictitiousDataConfirmedAt) {
 public record ChangeEvent(String action,Instant at,String doctorInpe) {}
}