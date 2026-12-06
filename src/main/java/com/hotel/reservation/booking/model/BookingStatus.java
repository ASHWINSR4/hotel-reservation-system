package com.hotel.reservation.booking.model;

/** Where a booking is in its life (PRD 2.4). Stored by name. */
public enum BookingStatus {
    /** Holds a room for a short time until payment confirms it. */
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No-show");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
