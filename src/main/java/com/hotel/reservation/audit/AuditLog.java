package com.hotel.reservation.audit;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One audit entry: who did what, to which record, and when (PRD 2.7). Entries are written once and
 * never changed or deleted, so this class has no setters and does not extend BaseEntity (which
 * tracks updates). Create entries through {@link AuditService}.
 */
@Entity
@Immutable
@Table(name = "audit_log")
public class AuditLog {

    static final int EMAIL_LENGTH = 254;
    static final int ENTITY_TYPE_LENGTH = 50;
    static final int DETAILS_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant timestamp;

    /** Null when nobody was signed in, such as a failed sign-in. */
    @Column(name = "actor_user_id", updatable = false)
    private Long actorUserId;

    @Column(name = "actor_email", updatable = false, length = EMAIL_LENGTH)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 50)
    private AuditAction action;

    @Column(name = "entity_type", updatable = false, length = ENTITY_TYPE_LENGTH)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private Long entityId;

    @Column(updatable = false, length = DETAILS_LENGTH)
    private String details;

    protected AuditLog() {
        // for JPA
    }

    AuditLog(Instant timestamp, Long actorUserId, String actorEmail, AuditAction action, String entityType,
            Long entityId, String details) {
        this.timestamp = timestamp;
        this.actorUserId = actorUserId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public Long getActorUserId() {
        return actorUserId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public String getDetails() {
        return details;
    }
}
