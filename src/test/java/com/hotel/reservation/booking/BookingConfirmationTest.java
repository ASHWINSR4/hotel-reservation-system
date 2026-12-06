package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.service.BookingRuleException;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.model.RoomType;

/** confirm(...) is what the Payment step will call. There is no screen for it. */
class BookingConfirmationTest extends AbstractBookingTest {

    private RoomType type;
    private Booking booking;

    @BeforeEach
    void bookTheOnlyRoom() {
        type = typeWithRooms("Standard", 1);
        booking = bookings.create(type.getId(), day(5), day(7), 2);
    }

    @Test
    void aPendingBookingBecomesConfirmed() {
        Booking confirmed = bookings.confirm(booking.getId());

        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void confirmingWritesAnAuditEntry() {
        bookings.confirm(booking.getId());

        AuditLog entry = auditFor("Booking", booking.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.BOOKING_CONFIRMED);
        assertThat(entry.getDetails()).isEqualTo("Confirmed booking " + booking.getReference());
    }

    @Test
    void onlyAPendingBookingCanBeConfirmed() {
        bookings.confirm(booking.getId());
        assertThatThrownBy(() -> bookings.confirm(booking.getId())).isInstanceOf(BusinessRuleException.class);

        Booking other = bookings.create(type.getId(), day(10), day(11), 2);
        bookings.cancel(other.getId());
        assertThatThrownBy(() -> bookings.confirm(other.getId())).isInstanceOf(BusinessRuleException.class)
                .hasMessage("Only a pending booking can be confirmed.");
    }

    @Test
    void anUnknownBookingIsNotFound() {
        assertThatThrownBy(() -> bookings.confirm(999_999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void anExpiredHoldCanStillBeConfirmedIfTheRoomIsFree() {
        setNow(NOW.plus(Duration.ofMinutes(45)));

        assertThat(bookings.confirm(booking.getId()).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void anExpiredHoldCannotBeConfirmedOnceSomeoneElseHasTheRoom() {
        setNow(NOW.plus(Duration.ofMinutes(45)));
        signInAs(bob);
        bookings.create(type.getId(), day(5), day(7), 2);

        signInAs(alice);
        assertThatThrownBy(() -> bookings.confirm(booking.getId()))
                .isInstanceOf(BookingRuleException.class)
                .hasMessageContaining("hold on this booking has run out");
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.PENDING);
    }
}
