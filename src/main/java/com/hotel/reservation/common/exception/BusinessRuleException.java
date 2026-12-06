package com.hotel.reservation.common.exception;

/** Thrown when a business rule is broken (for example overlapping booking dates). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
