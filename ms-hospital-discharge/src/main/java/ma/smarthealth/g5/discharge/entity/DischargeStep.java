package ma.smarthealth.g5.discharge.entity;

import jakarta.persistence.*;
import ma.smarthealth.g5.discharge.domain.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.LocalDateTime;

/** SQL DATETIME values represent UTC; database-generated timestamps are read-only. */
@Entity
@Table(name = "discharge_steps", uniqueConstraints = @UniqueConstraint(name = "uq_discharge_step", columnNames = {"discharge_id", "step_type"}))
public class DischargeStep {
    // MySQL BIGINT UNSIGNED exceeds Long.MAX_VALUE; values must remain within Java's signed range.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "discharge_id", nullable = false)
    private DischargeWorkflow discharge;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false)
    private DischargeStepType stepType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private DischargeStepStatus status = DischargeStepStatus.PENDING;

    @Column(name = "completed_at", columnDefinition = "datetime(3)")
    private LocalDateTime completedAt;

    @Column(name = "completed_by", length = 100)
    private String completedBy;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false, columnDefinition = "datetime(3)")
    private LocalDateTime updatedAt;

    public DischargeStep() {}

    public Long getId() { return id; }

    public DischargeWorkflow getDischarge() { return discharge; }
    public void setDischarge(DischargeWorkflow discharge) { this.discharge = discharge; }

    public DischargeStepType getStepType() { return stepType; }
    public void setStepType(DischargeStepType stepType) { this.stepType = stepType; }

    public DischargeStepStatus getStatus() { return status; }
    public void setStatus(DischargeStepStatus status) { this.status = status; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public String getCompletedBy() { return completedBy; }
    public void setCompletedBy(String completedBy) { this.completedBy = completedBy; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

}

