package com.hotel.reservation.room.service;

import org.springframework.stereotype.Component;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.common.security.CurrentActor;

/** Writes audit entries for room and room type changes, with the signed-in user as the actor. */
@Component
class RoomAuditor {

    static final String ROOM_TYPE = "RoomType";
    static final String ROOM = "Room";

    private final AuditService audit;

    RoomAuditor(AuditService audit) {
        this.audit = audit;
    }

    /** Details must be short and must never contain passwords, hashes, tokens or card data. */
    void record(AuditAction action, String entityType, Long entityId, String details) {
        CurrentActor actor = CurrentActor.current();
        audit.record(action, actor.userId(), actor.email(), entityType, entityId, details);
    }
}
