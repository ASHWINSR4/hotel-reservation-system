package com.hotel.reservation.booking.service;

import java.math.BigDecimal;

import com.hotel.reservation.room.model.RoomType;

/** A room type offered for a stay: what it costs and how many rooms are left. */
public record RoomTypeOffer(RoomType roomType, int nights, BigDecimal total, int availableRooms) {

    public boolean isAvailable() {
        return availableRooms > 0;
    }
}
