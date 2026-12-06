package com.hotel.reservation.booking.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

/** A booking rule was broken. {@link #getField()} names the form field to show the message on, or is null. */
public class BookingRuleException extends BusinessRuleException {

    private final String field;

    public BookingRuleException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
