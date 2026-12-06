package com.hotel.reservation.room.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.dto.RoomTypeForm;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;

/**
 * Room types (PRD 2.2, flows A and B). Admins change them; receptionists can only read.
 * Every change is written to the audit log in the same transaction.
 */
@Service
public class RoomTypeService {

    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String STAFF = "hasAnyRole('ADMIN','RECEPTIONIST')";

    private final RoomTypeRepository types;
    private final RoomRepository rooms;
    private final RoomAuditor audit;

    RoomTypeService(RoomTypeRepository types, RoomRepository rooms, RoomAuditor audit) {
        this.types = types;
        this.rooms = rooms;
        this.audit = audit;
    }

    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public List<RoomType> findAll() {
        return types.findAllByOrderByNameAsc();
    }

    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public List<RoomType> findActive() {
        return types.findByActiveTrueOrderByNameAsc();
    }

    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public RoomType get(Long id) {
        return find(id);
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public RoomType create(RoomTypeForm form) {
        String name = form.getName() == null ? "" : form.getName().trim();
        if (types.existsByNameIgnoreCase(name)) {
            throw new DuplicateRoomTypeNameException(name);
        }
        RoomType type = new RoomType(name, form.getDescription(), form.getNightlyRate(),
                form.getMaxGuests() == null ? 0 : form.getMaxGuests(), form.getAmenities());
        type = save(type);
        audit.record(AuditAction.ROOM_TYPE_CREATED, RoomAuditor.ROOM_TYPE, type.getId(),
                "Created room type '" + type.getName() + "', rate " + type.getNightlyRate() + ", up to "
                        + type.getMaxGuests() + " guests");
        return type;
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public RoomType update(Long id, RoomTypeForm form) {
        RoomType type = find(id);
        String name = form.getName() == null ? "" : form.getName().trim();
        if (types.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateRoomTypeNameException(name);
        }
        List<String> changes = type.update(name, form.getDescription(), form.getNightlyRate(),
                form.getMaxGuests() == null ? 0 : form.getMaxGuests(), form.getAmenities());
        if (changes.isEmpty()) {
            return type;
        }
        type = save(type);
        audit.record(AuditAction.ROOM_TYPE_UPDATED, RoomAuditor.ROOM_TYPE, type.getId(),
                "Updated: " + String.join("; ", changes));
        return type;
    }

    /** Blocked while the type still has active rooms (PRD 2.2, flow B). */
    @PreAuthorize(ADMIN)
    @Transactional
    public void deactivate(Long id) {
        RoomType type = find(id);
        if (!type.isActive()) {
            throw new BusinessRuleException("The room type '" + type.getName() + "' is already deactivated.");
        }
        long activeRooms = rooms.countByRoomTypeAndActiveTrue(type);
        if (activeRooms > 0) {
            throw new BusinessRuleException("The room type '" + type.getName() + "' cannot be deactivated while it has "
                    + activeRooms + " active " + (activeRooms == 1 ? "room" : "rooms")
                    + ". Deactivate " + (activeRooms == 1 ? "that room" : "those rooms") + " first.");
        }
        type.deactivate();
        types.saveAndFlush(type);
        audit.record(AuditAction.ROOM_TYPE_DEACTIVATED, RoomAuditor.ROOM_TYPE, type.getId(),
                "Deactivated room type '" + type.getName() + "'");
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public void reactivate(Long id) {
        RoomType type = find(id);
        if (type.isActive()) {
            throw new BusinessRuleException("The room type '" + type.getName() + "' is already active.");
        }
        type.activate();
        types.saveAndFlush(type);
        audit.record(AuditAction.ROOM_TYPE_REACTIVATED, RoomAuditor.ROOM_TYPE, type.getId(),
                "Reactivated room type '" + type.getName() + "'");
    }

    private RoomType find(Long id) {
        return types.findById(id).orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
    }

    /** Flushes now, so a second request that slipped past the name check fails here and not later. */
    private RoomType save(RoomType type) {
        try {
            return types.saveAndFlush(type);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateRoomTypeNameException(type.getName());
        }
    }
}
