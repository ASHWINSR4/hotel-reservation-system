package com.hotel.reservation.booking.service;

import java.math.BigDecimal;
import java.time.ZonedDateTime;

import com.hotel.reservation.booking.model.Booking;

/**
 * What cancelling a booking would cost right now (PRD 2.4, flow D). Cancelling is free until 24 hours
 * before check-in time; after that the fee is one night's rate.
 *
 * @param freeUntil the last moment cancelling is free, in the hotel's time zone
 */
public record CancellationQuote(Booking booking, BigDecimal fee, ZonedDateTime freeUntil) {

    public boolean isFree() {
        return fee.signum() == 0;
    }
}
