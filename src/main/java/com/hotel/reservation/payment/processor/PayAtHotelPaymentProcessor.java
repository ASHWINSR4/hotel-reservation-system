package com.hotel.reservation.payment.processor;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;

@Component
public class PayAtHotelPaymentProcessor extends PaymentProcessor {

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.PAY_AT_HOTEL;
    }

    @Override
    public PaymentOutcome process(BigDecimal amount, String paymentToken) {
        return new PaymentOutcome(PaymentStatus.PENDING_AT_HOTEL, null, null);
    }
}