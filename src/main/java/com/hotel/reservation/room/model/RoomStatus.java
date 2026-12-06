package com.hotel.reservation.room.model;

/**
 * What a room can be set to by hand. Reserved, Occupied and Cleaning (PRD 2.2) come with
 * reservations and housekeeping. Stored by name.
 */
public enum RoomStatus {
    AVAILABLE("Available"),
    OUT_OF_SERVICE("Out of service");

    private final String label;

    RoomStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
