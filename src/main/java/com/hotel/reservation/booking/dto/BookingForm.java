package com.hotel.reservation.booking.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * The stay a guest asks for: used by the search form, the review page and the booking request. The
 * room type is only needed from the review page on. Prices are never taken from the request.
 */
public class BookingForm {

    private Long roomTypeId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @NotNull(message = "Choose a check-in date.")
    private LocalDate checkIn;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @NotNull(message = "Choose a check-out date.")
    private LocalDate checkOut;

    @NotNull(message = "Enter the number of guests.")
    @Min(value = 1, message = "Enter at least 1 guest.")
    @Max(value = 20, message = "Enter at most 20 guests.")
    private Integer guests;

    public Long getRoomTypeId() {
        return roomTypeId;
    }

    public void setRoomTypeId(Long roomTypeId) {
        this.roomTypeId = roomTypeId;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public Integer getGuests() {
        return guests;
    }

    public void setGuests(Integer guests) {
        this.guests = guests;
    }
}
