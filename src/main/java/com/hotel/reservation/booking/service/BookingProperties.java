package com.hotel.reservation.booking.service;

import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** app.booking.* settings. The time zone is the hotel's (app.hotel.time-zone). */
@Component
@ConfigurationProperties(prefix = "app.booking")
public class BookingProperties {

    /** How many minutes a pending booking keeps its room before it counts as abandoned. */
    private int holdMinutes = 30;

    /** Check-in time on the arrival date. The free cancellation window ends 24 hours before it. */
    private LocalTime checkinTime = LocalTime.of(14, 0);

    /** The longest stay, in nights. */
    private int maxNights = 30;

    public int getHoldMinutes() {
        return holdMinutes;
    }

    public void setHoldMinutes(int holdMinutes) {
        this.holdMinutes = holdMinutes;
    }

    public LocalTime getCheckinTime() {
        return checkinTime;
    }

    public void setCheckinTime(LocalTime checkinTime) {
        this.checkinTime = checkinTime;
    }

    public int getMaxNights() {
        return maxNights;
    }

    public void setMaxNights(int maxNights) {
        this.maxNights = maxNights;
    }
}
