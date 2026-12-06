package com.hotel.reservation.room.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

public class DuplicateRoomNumberException extends BusinessRuleException {

    public DuplicateRoomNumberException(String number) {
        super("Room " + number + " already exists.");
    }
}
