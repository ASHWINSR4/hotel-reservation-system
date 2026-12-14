package com.hotel.reservation.payment.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.Repository;

import com.hotel.reservation.payment.model.Payment;

/**
 * Payment rows are never edited or deleted, so this extends the empty Repository interface and has
 * no delete methods. Do not change it to JpaRepository or CrudRepository.
 */
public interface PaymentRepository extends Repository<Payment, Long> {

    Payment saveAndFlush(Payment payment);

    Optional<Payment> findById(Long id);

    List<Payment> findByBookingIdOrderByIdAsc(Long bookingId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);
}