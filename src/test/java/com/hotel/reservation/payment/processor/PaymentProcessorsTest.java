package com.hotel.reservation.payment.processor;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;

/** Plain unit tests for the three payment processors. No Spring context. */
class PaymentProcessorsTest {

    private static final BigDecimal AMOUNT = new BigDecimal("200.00");

    private final PayAtHotelPaymentProcessor payAtHotel = new PayAtHotelPaymentProcessor();
    private final CardPaymentProcessor card = new CardPaymentProcessor();
    private final PayPalPaymentProcessor payPal = new PayPalPaymentProcessor();

    @Test
    void eachProcessorReportsItsMethod() {
        assertThat(payAtHotel.getMethod()).isEqualTo(PaymentMethod.PAY_AT_HOTEL);
        assertThat(card.getMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(payPal.getMethod()).isEqualTo(PaymentMethod.PAYPAL);
    }

    @Test
    void payAtHotelIsPendingAtTheHotel() {
        PaymentOutcome outcome = payAtHotel.process(AMOUNT, null);

        assertThat(outcome.status()).isEqualTo(PaymentStatus.PENDING_AT_HOTEL);
        assertThat(outcome.gatewayReference()).isNull();
        assertThat(outcome.failureReason()).isNull();
    }

    @Test
    void aNormalCardTokenSucceeds() {
        PaymentOutcome outcome = card.process(AMOUNT, "tok_visa");

        assertThat(outcome.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(outcome.gatewayReference()).startsWith("SIM-");
        assertThat(outcome.failureReason()).isNull();
    }

    @Test
    void theDeclineTokenFailsTheCardPayment() {
        PaymentOutcome outcome = card.process(AMOUNT, CardPaymentProcessor.DECLINE_TOKEN);

        assertThat(outcome.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(outcome.gatewayReference()).isNull();
        assertThat(outcome.failureReason()).isNotNull();
    }

    @Test
    void aNormalPayPalTokenSucceeds() {
        PaymentOutcome outcome = payPal.process(AMOUNT, "tok_paypal");

        assertThat(outcome.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(outcome.gatewayReference()).startsWith("SIM-");
        assertThat(outcome.failureReason()).isNull();
    }

    @Test
    void theDeclineTokenFailsThePayPalPayment() {
        PaymentOutcome outcome = payPal.process(AMOUNT, PayPalPaymentProcessor.DECLINE_TOKEN);

        assertThat(outcome.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(outcome.gatewayReference()).isNull();
        assertThat(outcome.failureReason()).isNotNull();
    }
}
