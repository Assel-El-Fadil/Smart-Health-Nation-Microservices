package com.g5.scribe.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="scribe_jobs")
public class ScribeJob {
 @Id public String id=UUID.randomUUID().toString();
 @Column(name="patient_ins",nullable=false,length=100) public String patientIns;
 @Column(name="encounter_id",nullable=false,length=100) public String encounterId;
 @Column(name="doctor_inpe",nullable=false,length=100) public String doctorInpe;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=40) public ScribeJobStatus status=ScribeJobStatus.CREATED;
 @Column(name="created_at",nullable=false) public Instant createdAt=Instant.now();
 @Column(name="validated_at") public Instant validatedAt;
 @Column(name="validated_by",length=100) public String validatedBy;
 @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LONGVARCHAR) public String transcription;
  @Column(name="updated_at") public Instant updatedAt=Instant.now();
 @Column(name="ai_mode",nullable=false,length=10) public String aiMode="mock";
 @Column(name="recording_authorized_at") public Instant recordingAuthorizedAt;
 @Column(name="last_error",length=500) public String lastError;
 @Column(name="error_code",length=40) public String errorCode;
 @Column(name="error_http_status") public Integer errorHttpStatus;
 @Column(name="source_workflow",nullable=false,length=30) public String sourceWorkflow="SCRIBE";
 @Column(name="revision_of",length=36) public String revisionOf;
 @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LONGVARCHAR) @Column(name="change_history") public String changeHistory;
  @Enumerated(EnumType.STRING) @Column(name="report_template",nullable=false,length=20) public com.g5.scribe.dto.ReportTemplate reportTemplate=com.g5.scribe.dto.ReportTemplate.CONSULTATION;
 @Column(name="fictitious_data_confirmed_at") public Instant fictitiousDataConfirmedAt;
 @Version public long version;
}