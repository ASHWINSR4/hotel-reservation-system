package com.hotel.reservation.user.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

public class EmailAlreadyRegisteredException extends BusinessRuleException {

    public EmailAlreadyRegisteredException() {
        super("That email is already registered.");
    }
}
