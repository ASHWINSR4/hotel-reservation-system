package com.hotel.reservation.payment.model;

import java.math.BigDecimal;

import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.common.model.BaseEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import com.hotel.reservation.common.exception.BusinessRuleException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.RoundingMode;
import java.util.Objects;


@Entity
@Table(name = "payment")
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private PaymentEntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "gateway_reference", length = 100)
    private String gatewayReference;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 64)
    private String idempotencyKey;

    @Column(length = 255)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_payment_id")
    private Payment relatedPayment;

    protected Payment() {
        // for JPA
    }

    public Payment(Booking booking, PaymentEntryType entryType, PaymentMethod method,
                   PaymentStatus status, BigDecimal amount, String gatewayReference,
                   String idempotencyKey, String reason, Payment relatedPayment) {
        this.booking = Objects.requireNonNull(booking, "booking");
        this.entryType = Objects.requireNonNull(entryType, "entryType");
        this.method = Objects.requireNonNull(method, "method");
        this.status = Objects.requireNonNull(status, "status");
        this.amount = checkAmount(amount);
        this.gatewayReference = gatewayReference;
        this.idempotencyKey = checkKey(idempotencyKey);
        this.reason = reason;
        this.relatedPayment = relatedPayment;
    }

    private static BigDecimal checkAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("The payment amount must be more than 0.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException("The payment amount can have at most 2 decimal places.");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String checkKey(String key) {
        String trimmed = key == null ? "" : key.trim();
        if (trimmed.isEmpty() || trimmed.length() > 64) {
            throw new BusinessRuleException("A payment needs a reference key of 1 to 64 characters.");
        }
        return trimmed;
    }

    public Booking getBooking() {
        return booking;
    }

    public PaymentEntryType getEntryType() {
        return entryType;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getGatewayReference() {
        return gatewayReference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getReason() {
        return reason;
    }

    public Payment getRelatedPayment() {
        return relatedPayment;
    }

}