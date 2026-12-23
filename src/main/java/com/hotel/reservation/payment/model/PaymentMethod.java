package com.hotel.reservation.payment.model;

public enum PaymentMethod {
    CARD("Card"),
    PAYPAL("PayPal"),
    PAY_AT_HOTEL("Pay at hotel");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
