package com.hotel.reservation.payment.processor;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;

/**
 * A simulated PayPal gateway for test mode. No real money moves. The payment token is whatever the
 * gateway gives us. The token {@link #DECLINE_TOKEN} is always declined.
 */
@Component
public class PayPalPaymentProcessor extends PaymentProcessor {

    public static final String DECLINE_TOKEN = "tok_decline";

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.PAYPAL;
    }

    @Override
    public PaymentOutcome process(BigDecimal amount, String paymentToken) {
        if (DECLINE_TOKEN.equals(paymentToken)) {
            return new PaymentOutcome(PaymentStatus.FAILED, null, "PayPal declined the payment.");
        }
        return new PaymentOutcome(PaymentStatus.SUCCEEDED, "SIM-PP-" + UUID.randomUUID(), null);
    }
}
