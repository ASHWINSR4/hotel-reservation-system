package com.hotel.reservation.payment.service;

import java.util.List;
import java.util.Optional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.common.security.CurrentActor;
import com.hotel.reservation.payment.processor.PaymentOutcome;
import com.hotel.reservation.payment.processor.PaymentProcessor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.model.PaymentEntryType;
import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;
import com.hotel.reservation.payment.repository.PaymentRepository;
import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.common.security.CurrentActor;
/**
 * Takes payments for bookings. Payment rows are never edited or deleted;
 * a refund or reversal is a new row.
 */
@Service 
public class  PaymentService {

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
        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Optional<Booking> found = bookings.findWithDetailsById(bookingId);
        if (found.isEmpty()) {
            throw new ResourceNotFoundException("Booking not found");
        }
        Booking booking = found.get();

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("Only a pending booking can be paid for.");
        }

        Payment payment = payments.saveAndFlush(new Payment(
                booking,
                PaymentEntryType.PAYMENT,
                PaymentMethod.PAY_AT_HOTEL,
                PaymentStatus.PENDING_AT_HOTEL,
                booking.getTotalAmount(),
                null,
                idempotencyKey,
                null,
                null));


        CurrentActor actor = CurrentActor.current();
        audit.record(AuditAction.PAYMENT_PENDING_AT_HOTEL, actor.userId(), actor.email(),
                "Payment", payment.getId(),
                "Pay at hotel chosen for booking " + booking.getReference()
                        + ", amount " + payment.getAmount());

        bookingService.confirm(booking.getId());

        return payment;
    }

    private PaymentProcessor processorFor(PaymentMethod method){
        for (int i = 0; i < processors.size(); i++){
            PaymentProcessor processor = processors.get(i);
            if(processor.getMethod() == method){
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










}

