package ma.smarthealth.g5.discharge.entity;

import jakarta.persistence.*;
import ma.smarthealth.g5.discharge.domain.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.LocalDateTime;

/** SQL DATETIME values represent UTC; database-generated timestamps are read-only. */
@Entity
@Table(name = "discharge_events")
public class DischargeEvent {
    // MySQL BIGINT UNSIGNED exceeds Long.MAX_VALUE; values must remain within Java's signed range.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "discharge_id", nullable = false)
    private DischargeWorkflow discharge;

    @Column(name = "event_type", nullable = false, length = 70)
    private String eventType;

    @Column(name = "actor_id", length = 100)
    private String actorId;

    /** Technical or business metadata only; never include clinical content. */
    @Column(name = "details", length = 500)
    private String details;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false, columnDefinition = "datetime(3)")
    private LocalDateTime createdAt;

    public DischargeEvent() {}

    public Long getId() { return id; }

    public DischargeWorkflow getDischarge() { return discharge; }
    public void setDischarge(DischargeWorkflow discharge) { this.discharge = discharge; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public LocalDateTime getCreatedAt() { return createdAt; }

}

