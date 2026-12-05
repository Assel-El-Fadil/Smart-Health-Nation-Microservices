package ma.smarthealth.g5.discharge.entity;

import jakarta.persistence.*;
import ma.smarthealth.g5.discharge.domain.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.LocalDateTime;

/** SQL DATETIME values represent UTC; database-generated timestamps are read-only. */
@Entity
@Table(name = "discharge_workflows")
public class DischargeWorkflow {
    // MySQL BIGINT UNSIGNED exceeds Long.MAX_VALUE; values must remain within Java's signed range.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "patient_ins", nullable = false, length = 64)
    private String patientIns;

    @Column(name = "encounter_id", nullable = false, length = 100, unique = true)
    private String encounterId;

    @Column(name = "doctor_inpe", nullable = false, length = 64)
    private String doctorInpe;

    @Column(name = "hospital_id", nullable = false, length = 64)
    private String hospitalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private DischargeStatus status = DischargeStatus.PREPARING;

    @Column(name = "medical_validated_at", columnDefinition = "datetime(3)")
    private LocalDateTime medicalValidatedAt;

    @Column(name = "departure_confirmed_at", columnDefinition = "datetime(3)")
    private LocalDateTime departureConfirmedAt;

    @Column(name = "confirmed_by", length = 100)
    private String confirmedBy;

    @Column(name = "invoice_id", length = 100)
    private String invoiceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_status", nullable = false)
    private InvoiceStatus invoiceStatus = InvoiceStatus.NOT_CREATED;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false, columnDefinition = "datetime(3)")
    private LocalDateTime createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false, columnDefinition = "datetime(3)")
    private LocalDateTime updatedAt;

    public DischargeWorkflow() {}

    public Long getId() { return id; }

    public String getPatientIns() { return patientIns; }
    public void setPatientIns(String patientIns) { this.patientIns = patientIns; }

    public String getEncounterId() { return encounterId; }
    public void setEncounterId(String encounterId) { this.encounterId = encounterId; }

    public String getDoctorInpe() { return doctorInpe; }
    public void setDoctorInpe(String doctorInpe) { this.doctorInpe = doctorInpe; }

    public String getHospitalId() { return hospitalId; }
    public void setHospitalId(String hospitalId) { this.hospitalId = hospitalId; }

    public DischargeStatus getStatus() { return status; }
    public void setStatus(DischargeStatus status) { this.status = status; }

    public LocalDateTime getMedicalValidatedAt() { return medicalValidatedAt; }
    public void setMedicalValidatedAt(LocalDateTime medicalValidatedAt) { this.medicalValidatedAt = medicalValidatedAt; }

    public LocalDateTime getDepartureConfirmedAt() { return departureConfirmedAt; }
    public void setDepartureConfirmedAt(LocalDateTime departureConfirmedAt) { this.departureConfirmedAt = departureConfirmedAt; }

    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }

    public String getInvoiceId() { return invoiceId; }
    public void setInvoiceId(String invoiceId) { this.invoiceId = invoiceId; }

    public InvoiceStatus getInvoiceStatus() { return invoiceStatus; }
    public void setInvoiceStatus(InvoiceStatus invoiceStatus) { this.invoiceStatus = invoiceStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

}

