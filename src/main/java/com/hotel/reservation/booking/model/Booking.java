package com.hotel.reservation.booking.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.model.BaseEntity;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.user.model.UserProfile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A guest's booking of a room type for a date range (PRD 2.4). No room number is assigned yet;
 * that happens at check-in. The nightly rate is copied from the room type when the booking is made,
 * so a later rate change does not touch it. Bookings are never deleted, only cancelled.
 *
 * <p>The date rules (not in the past, maximum stay, guests) are checked by BookingService, which
 * knows the hotel's time zone and settings. This class keeps the numbers and the status changes
 * consistent.
 */
@Entity
@Table(name = "booking")
public class Booking extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private UserProfile customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    @Column(nullable = false)
    private int guests;

    @Column(nullable = false)
    private int nights;

    /** Copied from the room type at booking time. */
    @Column(name = "nightly_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal nightlyRate;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    /** When the booking was made. A pending booking holds its room only for a while after this. */
    @Column(name = "booked_at", nullable = false)
    private Instant bookedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal cancellationFee = BigDecimal.ZERO.setScale(2);

    protected Booking() {
        // for JPA
    }

    public Booking(UserProfile customer, RoomType roomType, LocalDate checkIn, LocalDate checkOut, int guests,
            Instant bookedAt) {
        long stay = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (stay < 1) {
            throw new BusinessRuleException("The check-out date must be after the check-in date.");
        }
        if (guests < 1) {
            throw new BusinessRuleException("A booking needs at least 1 guest.");
        }
        this.customer = customer;
        this.roomType = roomType;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.guests = guests;
        this.nights = (int) stay;
        this.nightlyRate = roomType.getNightlyRate();
        this.totalAmount = nightlyRate.multiply(BigDecimal.valueOf(nights)).setScale(2, RoundingMode.UNNECESSARY);
        this.bookedAt = bookedAt;
    }

    /** What the guest sees and quotes, for example BK-000042. */
    public String getReference() {
        return getId() == null ? null : String.format("BK-%06d", getId());
    }

    /** Pending to confirmed, once payment succeeds. */
    public void confirm() {
        if (status != BookingStatus.PENDING) {
            throw new BusinessRuleException("Only a pending booking can be confirmed.");
        }
        this.status = BookingStatus.CONFIRMED;
    }

    /** Pending or confirmed to cancelled, recording the fee. The room is released because only pending and confirmed bookings count. */
    public void cancel(Instant at, BigDecimal fee) {
        if (!isCancellable()) {
            throw new BusinessRuleException("This booking is already " + status.getLabel().toLowerCase() + ".");
        }
        this.status = BookingStatus.CANCELLED;
        this.cancelledAt = at;
        this.cancellationFee = fee.setScale(2, RoundingMode.UNNECESSARY);
    }

    public boolean isCancellable() {
        return status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED;
    }

    public UserProfile getCustomer() {
        return customer;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public int getGuests() {
        return guests;
    }

    public int getNights() {
        return nights;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getBookedAt() {
        return bookedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public BigDecimal getCancellationFee() {
        return cancellationFee;
    }
}
