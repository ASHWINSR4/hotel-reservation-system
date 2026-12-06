package com.hotel.reservation.room.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

public class DuplicateRoomTypeNameException extends BusinessRuleException {

    public DuplicateRoomTypeNameException(String name) {
        super("A room type named '" + name + "' already exists.");
    }
}
