package com.hotel.reservation.booking.controller;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.SmartValidator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.hotel.reservation.booking.dto.BookingForm;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.service.BookingRuleException;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.booking.service.CancellationQuote;
import com.hotel.reservation.common.config.HotelProperties;
import com.hotel.reservation.payment.service.PaymentService;

/** The customer's booking screens. Only customers reach /bookings/** (see SecurityConfig). */
@Controller
@RequestMapping("/bookings")
class BookingController {

    private static final String SEARCH = "redirect:/bookings/search";

    private final BookingService bookings;
    private final PaymentService payments;
    private final SmartValidator validator;
    private final DateTimeFormatter timeFormat;

    BookingController(BookingService bookings, PaymentService payments, SmartValidator validator,
            HotelProperties hotel) {
        this.bookings = bookings;
        this.payments = payments;
        this.validator = validator;
        String zone = hotel.getTimeZone();
        ZoneId hotelZone = zone == null || zone.isBlank() ? ZoneOffset.UTC : ZoneId.of(zone);
        this.timeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(hotelZone);
    }

    /** The search form, and the results once it has been filled in. */
    @GetMapping("/search")
    String search(@ModelAttribute("form") BookingForm form, BindingResult result,
            @RequestParam Map<String, String> params, Model model) {
        if (params.isEmpty()) {
            return "booking-search";
        }
        validator.validate(form, result);
        if (!result.hasErrors()) {
            try {
                model.addAttribute("offers", bookings.search(form.getCheckIn(), form.getCheckOut(), form.getGuests()));
            } catch (BookingRuleException e) {
                reject(result, e);
            }
        }
        return "booking-search";
    }

    /** Dates, guests, rate and total, before anything is booked. */
    @GetMapping("/review")
    String review(@ModelAttribute("form") BookingForm form, BindingResult result, Model model,
            RedirectAttributes flash) {
        if (!valid(form, result)) {
            return bounce(flash, "Please check the room, dates and guests and try again.", form);
        }
        try {
            model.addAttribute("offer",
                    bookings.quote(form.getRoomTypeId(), form.getCheckIn(), form.getCheckOut(), form.getGuests()));
            return "booking-review";
        } catch (BookingRuleException e) {
            return bounce(flash, e.getMessage(), form);
        }
    }

    @PostMapping
    String create(@ModelAttribute("form") BookingForm form, BindingResult result, RedirectAttributes flash) {
        if (!valid(form, result)) {
            return bounce(flash, "Please check the room, dates and guests and try again.", form);
        }
        try {
            Booking booking = bookings.create(form.getRoomTypeId(), form.getCheckIn(), form.getCheckOut(),
                    form.getGuests());
            return "redirect:/bookings/" + booking.getId() + "?created";
        } catch (BookingRuleException e) {
            return bounce(flash, e.getMessage(), form);
        }
    }

    @GetMapping
    String mine(Model model) {
        model.addAttribute("bookings", bookings.findMine());
        return "my-bookings";
    }

    @GetMapping("/{id}")
    String show(@PathVariable Long id, @RequestParam(name = "created", required = false) String created,
            Model model) {
        Booking booking = bookings.getMine(id);
        model.addAttribute("booking", booking);
        model.addAttribute("summary", payments.summaryFor(id));
        model.addAttribute("created", created != null);
        model.addAttribute("cancelledAt",
                booking.getCancelledAt() == null ? null : timeFormat.format(booking.getCancelledAt()));
        return "booking-detail";
    }

    /** Shows the fee, and asks the customer to confirm. */
    @GetMapping("/{id}/cancel")
    String showCancel(@PathVariable Long id, Model model, RedirectAttributes flash) {
        try {
            model.addAttribute("quote", bookings.quoteCancellation(id));
            return "booking-cancel";
        } catch (BookingRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/bookings";
        }
    }

    /**
     * Cancels. The fee the customer was shown comes back with the request; if time has moved the fee
     * since then, nothing is cancelled and the new fee is shown instead.
     */
    @PostMapping("/{id}/cancel")
    String cancel(@PathVariable Long id, @RequestParam(name = "expectedFee", required = false) BigDecimal expectedFee,
            RedirectAttributes flash) {
        try {
            CancellationQuote quote = bookings.quoteCancellation(id);
            if (expectedFee == null || quote.fee().compareTo(expectedFee) != 0) {
                flash.addFlashAttribute("error", "The cancellation fee is now " + quote.fee()
                        + ". Please check it and confirm again.");
                return "redirect:/bookings/" + id + "/cancel";
            }
            Booking booking = payments.cancelAndRefund(id);
            BigDecimal refunded = payments.summaryFor(id).refunded();
            flash.addFlashAttribute("message", "Booking " + booking.getReference() + " was cancelled. "
                    + (quote.isFree() ? "There is no cancellation fee." : "Cancellation fee: " + quote.fee() + ".")
                    + (refunded.signum() > 0 ? " Refunded: " + refunded + "." : ""));
        } catch (BookingRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/bookings";
    }

    private boolean valid(BookingForm form, BindingResult result) {
        validator.validate(form, result);
        return !result.hasErrors() && form.getRoomTypeId() != null;
    }

    /** Back to the search page with the dates kept and a message. */
    private static String bounce(RedirectAttributes flash, String message, BookingForm form) {
        flash.addFlashAttribute("error", message);
        if (form.getCheckIn() != null) {
            flash.addAttribute("checkIn", form.getCheckIn());
        }
        if (form.getCheckOut() != null) {
            flash.addAttribute("checkOut", form.getCheckOut());
        }
        if (form.getGuests() != null) {
            flash.addAttribute("guests", form.getGuests());
        }
        return SEARCH;
    }

    /** A message about one field goes on that field; any other rule is shown at the top of the form. */
    private static void reject(BindingResult result, BookingRuleException e) {
        if (e.getField() != null && result.getFieldError(e.getField()) == null) {
            result.rejectValue(e.getField(), "rule", e.getMessage());
        } else {
            result.reject("rule", e.getMessage());
        }
    }
}
