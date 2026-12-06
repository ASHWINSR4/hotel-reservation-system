package com.hotel.reservation.booking.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.hotel.reservation.booking.model.Booking;

/**
 * Bookings are cancelled, never deleted, so this extends the empty Repository interface and has no
 * delete methods. Do not change it to JpaRepository or CrudRepository.
 */
public interface BookingRepository extends Repository<Booking, Long> {

    Booking saveAndFlush(Booking booking);

    /** The room type and customer are loaded too, because pages show them after the transaction has ended. */
    @Query("select b from Booking b join fetch b.roomType join fetch b.customer where b.id = :id")
    Optional<Booking> findWithDetailsById(@Param("id") Long id);

    @Query("select b from Booking b join fetch b.roomType where b.customer.id = :customerId "
            + "order by b.checkIn desc, b.id desc")
    List<Booking> findByCustomerId(@Param("customerId") Long customerId);

    @Query("select b from Booking b join fetch b.roomType join fetch b.customer order by b.id desc")
    List<Booking> findAllWithDetails();

    /**
     * How many bookings of this room type hold a room on some night between the two dates. Two stays
     * overlap when the existing check-in is before the new check-out and the existing check-out is
     * after the new check-in, so a guest leaving the day another arrives does not overlap.
     * Confirmed bookings always hold a room. A pending booking holds one only while it is newer than
     * the cutoff, so an abandoned one frees its room without any scheduled job.
     *
     * @param excludeId a booking to leave out (the one being confirmed), or -1 for none
     */
    @Query("select count(b) from Booking b where b.roomType.id = :roomTypeId "
            + "and b.checkIn < :checkOut and b.checkOut > :checkIn and b.id <> :excludeId "
            + "and (b.status = com.hotel.reservation.booking.model.BookingStatus.CONFIRMED "
            + "or (b.status = com.hotel.reservation.booking.model.BookingStatus.PENDING "
            + "and b.bookedAt > :holdCutoff))")
    long countHoldingRooms(@Param("roomTypeId") Long roomTypeId, @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut, @Param("holdCutoff") Instant holdCutoff,
            @Param("excludeId") Long excludeId);

    long count();
}
