package com.hotel.reservation.payment.controller;

import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.model.PaymentEntryType;
import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;
import com.hotel.reservation.payment.processor.CardPaymentProcessor;
import com.hotel.reservation.payment.service.PaymentService;

/**
 * The customer's payment screens. Only customers reach /bookings/** (see SecurityConfig). This is a
 * simulation: there is no card form, and no card number is ever asked for, accepted or logged. The
 * payment token is a fixed simulated string.
 */
@Controller
@RequestMapping("/bookings/{id}")
class PaymentController {

    private static final String SIMULATED_TOKEN = "tok_simulated";

    private final PaymentService payments;
    private final BookingService bookings;

    PaymentController(PaymentService payments, BookingService bookings) {
        this.payments = payments;
        this.bookings = bookings;
    }

    /** The pay page. Each time it is opened it gets a new idempotency key. */
    @GetMapping("/pay")
    String payPage(@PathVariable Long id, Model model, RedirectAttributes flash) {
        Booking booking = bookings.getMine(id);
        if (booking.getStatus() != BookingStatus.PENDING) {
            flash.addFlashAttribute("error", "Only a pending booking can be paid for.");
            return "redirect:/bookings/" + id;
        }
        model.addAttribute("booking", booking);
        model.addAttribute("methods", PaymentMethod.values());
        model.addAttribute("idempotencyKey", UUID.randomUUID().toString());
        return "payment-pay";
    }

    @PostMapping("/pay")
    String pay(@PathVariable Long id, @RequestParam("method") PaymentMethod method,
            @RequestParam("idempotencyKey") String idempotencyKey,
            @RequestParam(name = "simulateDecline", required = false) String simulateDecline,
            RedirectAttributes flash) {
        try {
            Payment payment = payments.pay(id, method, idempotencyKey, tokenFor(method, simulateDecline != null));
            if (payment.getStatus() == PaymentStatus.FAILED) {
                return "redirect:/bookings/" + id + "/pay-failed";
            }
            flash.addFlashAttribute("message", payment.getStatus() == PaymentStatus.PENDING_AT_HOTEL
                    ? "Your booking is confirmed. You will pay at the hotel."
                    : "Thank you, your payment succeeded and your booking is confirmed.");
            return "redirect:/bookings/" + id + "?paid";
        } catch (BusinessRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/bookings/" + id;
        }
    }

    /** Why the latest payment failed, with a way to try again. */
    @GetMapping("/pay-failed")
    String payFailed(@PathVariable Long id, Model model, RedirectAttributes flash) {
        Booking booking = bookings.getMine(id);
        Payment failed = null;
        for (Payment p : payments.summaryFor(id).payments()) {
            if (p.getEntryType() == PaymentEntryType.PAYMENT && p.getStatus() == PaymentStatus.FAILED) {
                failed = p;
            }
        }
        if (failed == null) {
            flash.addFlashAttribute("error", "There is no failed payment on this booking.");
            return "redirect:/bookings/" + id;
        }
        model.addAttribute("booking", booking);
        model.addAttribute("reason", failed.getReason());
        return "payment-failed";
    }

    /** Pay at hotel needs no token. Otherwise the tick box picks the decline token. */
    private static String tokenFor(PaymentMethod method, boolean simulateDecline) {
        if (method == PaymentMethod.PAY_AT_HOTEL) {
            return null;
        }
        return simulateDecline ? CardPaymentProcessor.DECLINE_TOKEN : SIMULATED_TOKEN;
    }
}
