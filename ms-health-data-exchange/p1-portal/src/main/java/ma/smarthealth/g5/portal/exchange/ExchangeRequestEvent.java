package ma.smarthealth.g5.portal.exchange;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "exchange_request_events")
public class ExchangeRequestEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "event_type", nullable = false, length = 60)
    private String eventType;

    @Column(name = "actor_id", length = 100)
    private String actorId;

    @Column(name = "details", length = 500)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected ExchangeRequestEvent() {
    }

    public ExchangeRequestEvent(Long requestId, String eventType, String actorId, String details) {
        this.requestId = requestId;
        this.eventType = eventType;
        this.actorId = actorId;
        this.details = details;
    }

    @PrePersist
    void setCreationTimestamp() {
        createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public Long id() { return id; }
    public Long requestId() { return requestId; }
    public String eventType() { return eventType; }
    public String actorId() { return actorId; }
    public String details() { return details; }
    public Instant createdAt() { return createdAt == null ? null : createdAt.toInstant(ZoneOffset.UTC); }
}
