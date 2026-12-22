package com.shopsmart.audit;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_log")
public class AuditEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long actorId;
    private String action;
    private String target;
    private Instant createdAt = Instant.now();

    protected AuditEntry() {}

    public AuditEntry(Long actorId, String action, String target) {
        this.actorId = actorId;
        this.action = action;
        this.target = target;
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getTarget() { return target; }
    public Instant getCreatedAt() { return createdAt; }
}
