package com.hotel.reservation.audit;

/** What happened. Stored by name, so never rename or remove a value that has been used. */
public enum AuditAction {
    SIGN_IN_SUCCEEDED("Signed in"),
    SIGN_IN_FAILED("Sign-in failed"),
    CUSTOMER_REGISTERED("Customer registered"),
    PASSWORD_RESET_REQUESTED("Password reset requested"),
    ROOM_TYPE_CREATED("Room type created"),
    ROOM_TYPE_UPDATED("Room type updated"),
    ROOM_TYPE_DEACTIVATED("Room type deactivated"),
    ROOM_TYPE_REACTIVATED("Room type reactivated"),
    ROOM_CREATED("Room created"),
    ROOM_UPDATED("Room updated"),
    ROOM_DEACTIVATED("Room deactivated"),
    ROOM_REACTIVATED("Room reactivated"),
    ROOM_MARKED_OUT_OF_SERVICE("Room marked out of service"),
    ROOM_MARKED_AVAILABLE("Room marked available"),
    BOOKING_CREATED("Booking created"),
    BOOKING_CONFIRMED("Booking confirmed"),
    BOOKING_CANCELLED("Booking cancelled"),
    PAYMENT_PENDING_AT_HOTEL("Payment pending at hotel"),
    PAYMENT_SUCCEEDED("Payment succeeded"),
    PAYMENT_FAILED("Payment failed"),
    PAYMENT_REFUNDED("Payment refunded");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    /** Wording shown on the audit log page. */
    public String getLabel() {
        return label;
    }
}
