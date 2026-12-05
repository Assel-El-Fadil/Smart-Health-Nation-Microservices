package ma.smarthealth.g5.portal.exchange;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "exchange_requests")
public class ExchangeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "patient_ins", nullable = false, length = 64)
    private String patientIns;

    @Column(name = "encounter_id", length = 100)
    private String encounterId;

    @Column(name = "requesting_doctor_inpe", nullable = false, length = 64)
    private String requestingDoctorInpe;

    @Column(name = "source_hospital_id", nullable = false, length = 64)
    private String sourceHospitalId;

    @Column(name = "target_hospital_id", nullable = false, length = 64)
    private String targetHospitalId;

    @Column(name = "document_reference", length = 255)
    private String documentReference;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ExchangeRequestStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ExchangeRequest() {
    }

    public ExchangeRequest(
            String patientIns,
            String encounterId,
            String requestingDoctorInpe,
            String sourceHospitalId,
            String targetHospitalId,
            String reason) {
        this.patientIns = patientIns;
        this.encounterId = encounterId;
        this.requestingDoctorInpe = requestingDoctorInpe;
        this.sourceHospitalId = sourceHospitalId;
        this.targetHospitalId = targetHospitalId;
        this.reason = reason;
        this.status = ExchangeRequestStatus.PENDING;
    }

    @PrePersist
    void setCreationTimestamps() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void setUpdatedTimestamp() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public Long id() { return id; }
    public String patientIns() { return patientIns; }
    public String encounterId() { return encounterId; }
    public String requestingDoctorInpe() { return requestingDoctorInpe; }
    public String sourceHospitalId() { return sourceHospitalId; }
    public String targetHospitalId() { return targetHospitalId; }
    public String documentReference() { return documentReference; }
    public String reason() { return reason; }
    public ExchangeRequestStatus status() { return status; }
    public Instant createdAt() { return createdAt == null ? null : createdAt.toInstant(ZoneOffset.UTC); }
    public Instant updatedAt() { return updatedAt == null ? null : updatedAt.toInstant(ZoneOffset.UTC); }
    public LocalDateTime createdAtUtc() { return createdAt; }
    public void setStatus(ExchangeRequestStatus status) { this.status = status; }
    public void setDocumentReference(String documentReference) { this.documentReference = documentReference; }
}
