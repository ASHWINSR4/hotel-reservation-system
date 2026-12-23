package com.hotel.reservation.payment.processor;

import com.hotel.reservation.payment.model.PaymentStatus;

public record PaymentOutcome(PaymentStatus status,  String gatewayReference, String failureReason){


}
