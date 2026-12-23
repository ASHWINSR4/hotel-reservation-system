package com.hotel.reservation.payment.model;

public enum PaymentEntryType {
    PAYMENT("Payment"),
    REFUND("Refund"),
    REVERSAL("Reversal");

    private final String label;

    PaymentEntryType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
