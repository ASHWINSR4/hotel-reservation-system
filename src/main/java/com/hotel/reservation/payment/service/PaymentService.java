package com.hotel.reservation.payment.service;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.common.security.CurrentActor;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.model.PaymentEntryType;
import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;
import com.hotel.reservation.payment.processor.PaymentOutcome;
import com.hotel.reservation.payment.processor.PaymentProcessor;
import com.hotel.reservation.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Takes payments for bookings. Payment rows are never edited or deleted;
 * a refund or reversal is a new row.
 */
@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final BookingRepository bookings;
    private final BookingService bookingService;
    private final AuditService audit;
    private final List<PaymentProcessor> processors;

    PaymentService(PaymentRepository payments, BookingRepository bookings,
                   BookingService bookingService, AuditService audit, List<PaymentProcessor> processors) {
        this.payments = payments;
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.audit = audit;
        this.processors = processors;
    }

    @Transactional
    public Payment payAtHotel(Long bookingId, String idempotencyKey) {
        return pay(bookingId, PaymentMethod.PAY_AT_HOTEL, idempotencyKey, null);
    }

    private PaymentProcessor processorFor(PaymentMethod method) {
        for (int i = 0; i < processors.size(); i++) {
            PaymentProcessor processor = processors.get(i);
            if (processor.getMethod() == method) {
                return processor;

            }
        }
        throw new BusinessRuleException("No processor found for payment method: " + method);
    }


    @Transactional
    public Payment pay(Long bookingId, PaymentMethod method, String idempotencyKey, String paymentToken) {
        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Optional<Booking> found = bookings.findWithDetailsById(bookingId);
        if (found.isEmpty()) {
            throw new ResourceNotFoundException("Booking not found");
        }
        Booking booking = found.get();
        Long me = CurrentActor.current().userId();
        if (me == null || !booking.getCustomer().getId().equals(me)) {
            throw new ResourceNotFoundException("Booking not found");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("Only a pending booking can be paid for.");
        }

        PaymentProcessor processor = processorFor(method);
        PaymentOutcome outcome = processor.process(booking.getTotalAmount(), paymentToken);

        Payment payment = payments.saveAndFlush(new Payment(
                booking,
                PaymentEntryType.PAYMENT,
                method,
                outcome.status(),
                booking.getTotalAmount(),
                outcome.gatewayReference(),
                idempotencyKey,
                outcome.failureReason(),
                null));

        CurrentActor actor = CurrentActor.current();
        audit.record(auditActionFor(outcome.status()), actor.userId(), actor.email(),
                "Payment", payment.getId(),
                method.getLabel() + " payment for booking " + booking.getReference()
                        + ": " + outcome.status().getLabel() + ", amount " + payment.getAmount());

        if (outcome.status() != PaymentStatus.FAILED) {
            bookingService.confirm(booking.getId());
        }
        return payment;
    }

    private static AuditAction auditActionFor(PaymentStatus status) {
        if (status == PaymentStatus.SUCCEEDED) {
            return AuditAction.PAYMENT_SUCCEEDED;
        }
        if (status == PaymentStatus.FAILED) {
            return AuditAction.PAYMENT_FAILED;
        }
        return AuditAction.PAYMENT_PENDING_AT_HOTEL;
    }

    @Transactional
    public Booking cancelAndRefund(Long bookingId) {
        Booking booking = bookingService.cancel(bookingId);

        List<Payment> all = payments.findByBookingIdOrderByIdAsc(bookingId);

        Payment paid = null;
        for (int i = 0; i < all.size(); i++) {
            Payment p = all.get(i);
            if (p.getEntryType() == PaymentEntryType.PAYMENT) {
                if (p.getStatus() == PaymentStatus.SUCCEEDED) {
                    paid = p;
                }
            }
        }
        if (paid == null) {
            return booking;
        }
        java.math.BigDecimal fee = booking.getCancellationFee();
        java.math.BigDecimal refundAmount = paid.getAmount().subtract(fee);

        if (refundAmount.signum() <= 0) {
            return booking;
        }

        Payment refund = payments.saveAndFlush(new Payment(
                booking,
                PaymentEntryType.REFUND,
                paid.getMethod(),
                PaymentStatus.SUCCEEDED,
                refundAmount,
                null,
                "refund-" + paid.getId(),
                "Booking cancelled",
                paid));

        CurrentActor actor = CurrentActor.current();
        audit.record(AuditAction.PAYMENT_REFUNDED, actor.userId(), actor.email(),
                "Payment", refund.getId(),
                "Refund of " + refund.getAmount() + " for booking " + booking.getReference()
                        + " (cancellation fee " + fee + ")");


        return booking;
    }

    /** The money on the customer's own booking. Someone else's booking looks the same as one that does not exist. */
    @Transactional(readOnly = true)
    public PaymentSummary summaryFor(Long bookingId) {
        Booking booking = bookingService.getMine(bookingId);
        List<Payment> all = payments.findByBookingIdOrderByIdAsc(bookingId);

        BigDecimal paid = BigDecimal.ZERO.setScale(2);
        BigDecimal refunded = BigDecimal.ZERO.setScale(2);
        for (Payment p : all) {
            if (p.getStatus() != PaymentStatus.SUCCEEDED) {
                continue;
            }
            if (p.getEntryType() == PaymentEntryType.PAYMENT) {
                paid = paid.add(p.getAmount());
            } else if (p.getEntryType() == PaymentEntryType.REFUND) {
                refunded = refunded.add(p.getAmount());
            }
        }

        BigDecimal outstanding = booking.getStatus() == BookingStatus.CANCELLED
                ? BigDecimal.ZERO.setScale(2)
                : booking.getTotalAmount().subtract(paid.subtract(refunded));
        return new PaymentSummary(paid, refunded, outstanding, all);
    }

}

