package com.hotel.reservation.payment.Service;

import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.repository.PaymentRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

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

    PaymentService(PaymentRepository payments, BookingRepository bookings,
                   BookingService bookingService, AuditService audit) {
        this.payments = payments;
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.audit = audit;
    }

    @Transactional
    public Payment payAtHotel(Long bookingId, String idempotencyKey){
        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if(existing.isPresent()) {
            return existing.get();
        }

        return null;
    }}
