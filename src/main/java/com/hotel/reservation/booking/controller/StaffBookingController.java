package com.hotel.reservation.booking.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.common.config.HotelProperties;

/** Read-only list of all bookings for the front desk. Receptionists and admins reach /staff/** (see SecurityConfig). */
@Controller
class StaffBookingController {

    private final BookingService bookings;
    private final DateTimeFormatter timeFormat;

    StaffBookingController(BookingService bookings, HotelProperties hotel) {
        this.bookings = bookings;
        String zone = hotel.getTimeZone();
        ZoneId hotelZone = zone == null || zone.isBlank() ? ZoneOffset.UTC : ZoneId.of(zone);
        this.timeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(hotelZone);
    }

    @GetMapping("/staff/bookings")
    String list(Model model) {
        List<Row> rows = bookings.findAll().stream()
                .map(b -> new Row(b.getReference(), b.getCustomer().getName(), b.getCustomer().getEmail(),
                        b.getRoomType().getName(), b.getCheckIn(), b.getCheckOut(), b.getNights(), b.getGuests(),
                        b.getTotalAmount(), b.getCancellationFee(), b.getStatus().getLabel(),
                        timeFormat.format(b.getBookedAt())))
                .toList();
        model.addAttribute("rows", rows);
        return "staff-bookings";
    }

    /** One table row, ready to display. */
    record Row(String reference, String customerName, String customerEmail, String roomType, LocalDate checkIn,
            LocalDate checkOut, int nights, int guests, BigDecimal total, BigDecimal cancellationFee, String status,
            String bookedAt) {
    }
}
