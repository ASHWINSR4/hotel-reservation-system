package com.hotel.reservation.payment.processor;

import com.hotel.reservation.payment.model.PaymentMethod;

import java.math.BigDecimal;


public abstract class PaymentProcessor {
    public abstract PaymentMethod getMethod();

    public abstract PaymentOutcome process(BigDecimal amount, String paymentToken);
}
