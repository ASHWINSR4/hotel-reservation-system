package com.hotel.reservation.payment.processor;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;

/**
 * A simulated card gateway for test mode. No real money moves and no card data is seen: the payment token
 * is whatever the gateway's secure form gives us. The token {@link #DECLINE_TOKEN} is always declined.
 */
@Component
public class CardPaymentProcessor extends PaymentProcessor {

    public static final String DECLINE_TOKEN = "tok_decline";

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.CARD;
    }

    @Override
    public PaymentOutcome process(BigDecimal amount, String paymentToken) {
        if (DECLINE_TOKEN.equals(paymentToken)) {
            return new PaymentOutcome(PaymentStatus.FAILED, null, "The card was declined.");
        }
        return new PaymentOutcome(PaymentStatus.SUCCEEDED, "SIM-" + UUID.randomUUID(), null);
    }
}
