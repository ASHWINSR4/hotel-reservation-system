package com.hotel.reservation.user.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

/** The reset link is unknown, already used, expired, or belongs to a deactivated account. */
public class InvalidResetTokenException extends BusinessRuleException {

    public InvalidResetTokenException() {
        super("This reset link is not valid any more.");
    }
}
