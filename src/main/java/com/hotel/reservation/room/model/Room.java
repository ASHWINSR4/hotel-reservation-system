package com.hotel.reservation.room.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A physical room (PRD 2.2). Rooms are deactivated, never deleted. A deactivated room is gone from
 * use; "out of service" is a temporary state of a room that is still in use.
 */
@Entity
@Table(name = "room")
public class Room extends BaseEntity {

    public static final int MIN_FLOOR = -5;
    public static final int MAX_FLOOR = 100;

    private static final Pattern NUMBER = Pattern.compile("[A-Z0-9-]{1,10}");

    @Column(name = "room_number", nullable = false, unique = true, length = 20)
    private String roomNumber;

    @Column(name = "floor_number", nullable = false)
    private int floor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoomStatus status = RoomStatus.AVAILABLE;

    @Column(nullable = false)
    private boolean active = true;

    protected Room() {
        // for JPA
    }

    public Room(String roomNumber, int floor, RoomType roomType) {
        this.roomNumber = normaliseNumber(roomNumber);
        this.floor = checkFloor(floor);
        this.roomType = roomType;
    }

    /** Room numbers are stored trimmed and in capitals, so "a-12" and "A-12" are the same room. */
    public static String normaliseNumber(String value) {
        String number = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!NUMBER.matcher(number).matches()) {
            throw new BusinessRuleException("Use 1 to 10 letters, numbers or dashes for the room number.");
        }
        return number;
    }

    /** Changes the details and returns what changed, as short phrases for the audit log (empty if nothing). */
    public List<String> update(String newNumber, int newFloor, RoomType newType) {
        String checkedNumber = normaliseNumber(newNumber);
        int checkedFloor = checkFloor(newFloor);

        List<String> changes = new ArrayList<>();
        if (!roomNumber.equals(checkedNumber)) {
            changes.add("number " + roomNumber + " -> " + checkedNumber);
        }
        if (floor != checkedFloor) {
            changes.add("floor " + floor + " -> " + checkedFloor);
        }
        if (!Objects.equals(roomType.getId(), newType.getId())) {
            changes.add("type '" + roomType.getName() + "' -> '" + newType.getName() + "'");
        }
        this.roomNumber = checkedNumber;
        this.floor = checkedFloor;
        this.roomType = newType;
        return changes;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public int getFloor() {
        return floor;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public void markOutOfService() {
        this.status = RoomStatus.OUT_OF_SERVICE;
    }

    public void markAvailable() {
        this.status = RoomStatus.AVAILABLE;
    }

    private static int checkFloor(int floor) {
        if (floor < MIN_FLOOR || floor > MAX_FLOOR) {
            throw new BusinessRuleException("The floor must be between " + MIN_FLOOR + " and " + MAX_FLOOR + ".");
        }
        return floor;
    }
}
