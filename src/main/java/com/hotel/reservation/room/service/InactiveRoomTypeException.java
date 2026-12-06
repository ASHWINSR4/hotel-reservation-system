package com.hotel.reservation.room.service;

import com.hotel.reservation.common.exception.BusinessRuleException;

/** A room cannot be put in a room type that is deactivated. */
public class InactiveRoomTypeException extends BusinessRuleException {

    public InactiveRoomTypeException(String typeName) {
        super("The room type '" + typeName + "' is deactivated. Choose an active room type, or reactivate it first.");
    }
}
