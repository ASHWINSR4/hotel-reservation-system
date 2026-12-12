package com.hotel.reservation.payment.model;

public enum PaymentStatus {
    SUCCEEDED("Succeeded"),
    FAILED("Failed"),
    PENDING_AT_HOTEL("Pending at hotel");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}