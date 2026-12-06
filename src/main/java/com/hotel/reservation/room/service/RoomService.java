package com.hotel.reservation.room.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.dto.RoomForm;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomStatus;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;

/**
 * Rooms (PRD 2.2, flows C and D). Admins change them; receptionists can only read.
 * Every change is written to the audit log in the same transaction.
 * Blocking a room that has future reservations comes with bookings.
 */
@Service
public class RoomService {

    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String STAFF = "hasAnyRole('ADMIN','RECEPTIONIST')";

    private final RoomRepository rooms;
    private final RoomTypeRepository types;
    private final RoomAuditor audit;

    RoomService(RoomRepository rooms, RoomTypeRepository types, RoomAuditor audit) {
        this.rooms = rooms;
        this.types = types;
        this.audit = audit;
    }

    /** Every room with its room type, by floor and number. */
    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public List<Room> findAll() {
        return rooms.findAllWithType();
    }

    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public Room get(Long id) {
        return find(id);
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public Room create(RoomForm form) {
        String number = Room.normaliseNumber(form.getRoomNumber());
        if (rooms.existsByRoomNumber(number)) {
            throw new DuplicateRoomNumberException(number);
        }
        RoomType type = activeType(form.getRoomTypeId());
        Room room = save(new Room(number, form.getFloor() == null ? 0 : form.getFloor(), type));
        audit.record(AuditAction.ROOM_CREATED, RoomAuditor.ROOM, room.getId(),
                "Created room " + room.getRoomNumber() + " (floor " + room.getFloor() + ", " + type.getName() + ")");
        return room;
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public Room update(Long id, RoomForm form) {
        Room room = find(id);
        String number = Room.normaliseNumber(form.getRoomNumber());
        if (rooms.existsByRoomNumberAndIdNot(number, id)) {
            throw new DuplicateRoomNumberException(number);
        }
        // Keeping a deactivated type is allowed; moving to one is not.
        RoomType type = room.getRoomType().getId().equals(form.getRoomTypeId())
                ? room.getRoomType()
                : activeType(form.getRoomTypeId());
        String before = room.getRoomNumber();
        List<String> changes = room.update(number, form.getFloor() == null ? 0 : form.getFloor(), type);
        if (changes.isEmpty()) {
            return room;
        }
        room = save(room);
        audit.record(AuditAction.ROOM_UPDATED, RoomAuditor.ROOM, room.getId(),
                "Updated room " + before + ": " + String.join("; ", changes));
        return room;
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public void deactivate(Long id) {
        Room room = find(id);
        if (!room.isActive()) {
            throw new BusinessRuleException("Room " + room.getRoomNumber() + " is already deactivated.");
        }
        room.deactivate();
        rooms.saveAndFlush(room);
        audit.record(AuditAction.ROOM_DEACTIVATED, RoomAuditor.ROOM, room.getId(),
                "Deactivated room " + room.getRoomNumber());
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public void reactivate(Long id) {
        Room room = find(id);
        if (room.isActive()) {
            throw new BusinessRuleException("Room " + room.getRoomNumber() + " is already active.");
        }
        if (!room.getRoomType().isActive()) {
            throw new BusinessRuleException("Room " + room.getRoomNumber() + " cannot be reactivated while its room type '"
                    + room.getRoomType().getName() + "' is deactivated. Reactivate the room type first.");
        }
        room.activate();
        rooms.saveAndFlush(room);
        audit.record(AuditAction.ROOM_REACTIVATED, RoomAuditor.ROOM, room.getId(),
                "Reactivated room " + room.getRoomNumber());
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public void markOutOfService(Long id) {
        Room room = activeRoom(id);
        if (room.getStatus() == RoomStatus.OUT_OF_SERVICE) {
            throw new BusinessRuleException("Room " + room.getRoomNumber() + " is already out of service.");
        }
        room.markOutOfService();
        rooms.saveAndFlush(room);
        audit.record(AuditAction.ROOM_MARKED_OUT_OF_SERVICE, RoomAuditor.ROOM, room.getId(),
                "Marked room " + room.getRoomNumber() + " out of service");
    }

    @PreAuthorize(ADMIN)
    @Transactional
    public void markAvailable(Long id) {
        Room room = activeRoom(id);
        if (room.getStatus() == RoomStatus.AVAILABLE) {
            throw new BusinessRuleException("Room " + room.getRoomNumber() + " is already available.");
        }
        room.markAvailable();
        rooms.saveAndFlush(room);
        audit.record(AuditAction.ROOM_MARKED_AVAILABLE, RoomAuditor.ROOM, room.getId(),
                "Marked room " + room.getRoomNumber() + " available");
    }

    private Room find(Long id) {
        return rooms.findWithTypeById(id).orElseThrow(() -> new ResourceNotFoundException("Room not found"));
    }

    /** The status of a deactivated room is not changed; it has to be reactivated first. */
    private Room activeRoom(Long id) {
        Room room = find(id);
        if (!room.isActive()) {
            throw new BusinessRuleException(
                    "Room " + room.getRoomNumber() + " is deactivated. Reactivate it before changing its status.");
        }
        return room;
    }

    private RoomType activeType(Long typeId) {
        if (typeId == null) {
            throw new BusinessRuleException("Choose a room type.");
        }
        RoomType type = types.findById(typeId).orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        if (!type.isActive()) {
            throw new InactiveRoomTypeException(type.getName());
        }
        return type;
    }

    /** Flushes now, so a second request that slipped past the number check fails here and not later. */
    private Room save(Room room) {
        try {
            return rooms.saveAndFlush(room);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateRoomNumberException(room.getRoomNumber());
        }
    }
}
