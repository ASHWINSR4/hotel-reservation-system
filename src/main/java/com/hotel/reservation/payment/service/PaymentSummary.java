package com.hotel.reservation.payment.service;

import java.math.BigDecimal;
import java.util.List;

import com.hotel.reservation.payment.model.Payment;

/**
 * A booking's money for the booking page: what has been paid, what has been refunded, what is still to pay,
 * and every payment row in the order it was made.
 */
public record PaymentSummary(BigDecimal paid, BigDecimal refunded, BigDecimal outstanding, List<Payment> payments) {
}
