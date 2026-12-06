package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.service.BookingRuleException;
import com.hotel.reservation.booking.service.CancellationQuote;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.model.RoomType;

/**
 * Free cancellation until 24 hours before check-in (14:00 hotel time), then one night's rate.
 * Check-in on day 5 is 14:00 on 15 June in Colombo, so the free window ends at 14:00 on 14 June,
 * which is 08:30 UTC.
 */
class BookingCancellationTest extends AbstractBookingTest {

    private static final Instant FREE_UNTIL = Instant.parse("2030-06-14T08:30:00Z");

    private RoomType type;
    private Booking booking;

    @BeforeEach
    void bookFiveDaysAhead() {
        type = typeWithRooms("Standard", 1);
        booking = bookings.create(type.getId(), day(5), day(7), 2);
    }

    @Test
    void cancellingWellInAdvanceIsFree() {
        CancellationQuote quote = bookings.quoteCancellation(booking.getId());

        assertThat(quote.isFree()).isTrue();
        assertThat(quote.fee()).isEqualByComparingTo("0.00");
        assertThat(quote.freeUntil().toInstant()).isEqualTo(FREE_UNTIL);
        assertThat(quote.freeUntil().getZone().getId()).isEqualTo("Asia/Colombo");
    }

    @Test
    void cancellingExactlyTwentyFourHoursBeforeIsStillFree() {
        setNow(FREE_UNTIL);

        assertThat(bookings.quoteCancellation(booking.getId()).isFree()).isTrue();
    }

    @Test
    void oneSecondLaterTheFeeIsOneNight() {
        setNow(FREE_UNTIL.plusSeconds(1));

        CancellationQuote quote = bookings.quoteCancellation(booking.getId());

        assertThat(quote.isFree()).isFalse();
        assertThat(quote.fee()).isEqualByComparingTo("100.00");
    }

    @Test
    void theFeeIsOneNightEvenForALongStay() {
        Booking longStay = bookings.create(type.getId(), day(20), day(27), 2);
        setNow(Instant.parse("2030-06-30T10:00:00Z"));

        assertThat(bookings.quoteCancellation(longStay.getId()).fee()).isEqualByComparingTo("100.00");
    }

    @Test
    void theFeeUsesTheRateTheBookingWasMadeWith() {
        type.update("Standard", null, new java.math.BigDecimal("180.00"), 2, null);
        types.saveAndFlush(type);
        setNow(FREE_UNTIL.plusSeconds(1));

        assertThat(bookings.quoteCancellation(booking.getId()).fee()).isEqualByComparingTo("100.00");
    }

    @Test
    void aFreeCancellationRecordsNoFeeAndReleasesTheRoom() {
        Booking cancelled = bookings.cancel(booking.getId());

        assertThat(cancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.getCancellationFee()).isEqualByComparingTo("0.00");
        assertThat(cancelled.getCancelledAt()).isEqualTo(NOW);
        assertThat(bookings.availableRooms(type.getId(), day(5), day(7))).isEqualTo(1);
    }

    @Test
    void aLateCancellationRecordsOneNightAsTheFee() {
        Instant late = FREE_UNTIL.plus(Duration.ofHours(3));
        setNow(late);

        Booking cancelled = bookings.cancel(booking.getId());

        assertThat(cancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.getCancellationFee()).isEqualByComparingTo("100.00");
        assertThat(cancelled.getCancelledAt()).isEqualTo(late);
        assertThat(cancelled.getTotalAmount()).isEqualByComparingTo("200.00");
    }

    @Test
    void aConfirmedBookingCanBeCancelledToo() {
        bookings.confirm(booking.getId());

        assertThat(bookings.cancel(booking.getId()).getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void aBookingCannotBeCancelledTwice() {
        bookings.cancel(booking.getId());

        assertThatThrownBy(() -> bookings.cancel(booking.getId())).isInstanceOf(BookingRuleException.class)
                .hasMessage("This booking is already cancelled.");
        assertThatThrownBy(() -> bookings.quoteCancellation(booking.getId())).isInstanceOf(BookingRuleException.class);
    }

    @Test
    void aCustomerCannotCancelSomeoneElsesBooking() {
        signInAs(bob);

        assertThatThrownBy(() -> bookings.cancel(booking.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> bookings.quoteCancellation(booking.getId()))
                .isInstanceOf(ResourceNotFoundException.class);

        signInAs(alice);
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void cancellingWritesAnAuditEntry() {
        bookings.cancel(booking.getId());

        AuditLog entry = auditFor("Booking", booking.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.BOOKING_CANCELLED);
        assertThat(entry.getActorUserId()).isEqualTo(alice.getId());
        assertThat(entry.getDetails()).contains(booking.getReference()).contains("fee 0.00")
                .contains("free cancellation");
    }

    @Test
    void aLateCancellationAuditEntryShowsTheFee() {
        setNow(FREE_UNTIL.plusSeconds(1));

        bookings.cancel(booking.getId());

        assertThat(auditFor("Booking", booking.getId()).get(0).getDetails()).contains("fee 100.00")
                .contains("one night");
    }
}
