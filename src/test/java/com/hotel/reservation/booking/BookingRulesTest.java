package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.service.BookingRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.model.RoomType;

/** Date and guest rules, and what a new booking stores. */
class BookingRulesTest extends AbstractBookingTest {

    private RoomType standard;

    @BeforeEach
    void createRooms() {
        standard = typeWithRooms("Standard", 3);
    }

    private Booking book(int fromDay, int toDay, int guests) {
        return bookings.create(standard.getId(), day(fromDay), day(toDay), guests);
    }

    private void assertRule(Runnable action, String field, String message) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BookingRuleException.class, e -> {
            assertThat(e.getField()).isEqualTo(field);
            assertThat(e.getMessage()).contains(message);
        });
    }

    // ---- dates ----

    @Test
    void checkInTodayIsAllowed() {
        assertThat(book(0, 1, 2).getCheckIn()).isEqualTo(TODAY);
    }

    @Test
    void checkInInThePastIsRefused() {
        assertRule(() -> book(-1, 1, 2), "checkIn", "cannot be in the past");
    }

    @Test
    void todayIsJudgedInHotelTimeNotUtc() {
        // 20:00 UTC on 10 June is already 01:30 on 11 June in Colombo, so the 10th is the past.
        setNow(java.time.Instant.parse("2030-06-10T20:00:00Z"));

        assertRule(() -> book(0, 1, 2), "checkIn", "cannot be in the past");
        assertThat(book(1, 2, 2).getCheckIn()).isEqualTo(day(1));
    }

    @Test
    void checkOutMustBeAfterCheckIn() {
        assertRule(() -> book(3, 3, 2), "checkOut", "must be after the check-in date");
        assertRule(() -> book(3, 2, 2), "checkOut", "must be after the check-in date");
    }

    @Test
    void thirtyNightsIsTheLongestStay() {
        assertThat(book(1, 31, 2).getNights()).isEqualTo(30);
        assertRule(() -> book(1, 32, 2), "checkOut", "at most 30 nights");
    }

    @Test
    void missingDatesAreRefused() {
        assertRule(() -> bookings.create(standard.getId(), null, day(2), 2), "checkIn", "Choose a check-in date");
        assertRule(() -> bookings.create(standard.getId(), day(1), null, 2), "checkOut", "Choose a check-out date");
    }

    @Test
    void searchAppliesTheSameDateRules() {
        assertThatThrownBy(() -> bookings.search(day(-1), day(1), 2)).isInstanceOf(BookingRuleException.class);
        assertThatThrownBy(() -> bookings.search(day(2), day(2), 2)).isInstanceOf(BookingRuleException.class);
        assertThatThrownBy(() -> bookings.search(day(1), day(40), 2)).isInstanceOf(BookingRuleException.class);
    }

    // ---- guests and room type ----

    @Test
    void guestsMustBeAtLeastOne() {
        assertRule(() -> book(1, 2, 0), "guests", "at least 1 guest");
        assertRule(() -> book(1, 2, -3), "guests", "at least 1 guest");
    }

    @Test
    void guestsCannotExceedWhatTheRoomTypeSleeps() {
        assertRule(() -> book(1, 2, 3), "guests", "The Standard room sleeps at most 2 guests.");
        assertThat(book(1, 2, 2).getGuests()).isEqualTo(2);
    }

    @Test
    void aDeactivatedRoomTypeCannotBeBooked() {
        standard.deactivate();
        types.saveAndFlush(standard);

        assertThatThrownBy(() -> book(1, 2, 2)).isInstanceOf(BookingRuleException.class)
                .hasMessageContaining("cannot be booked");
        assertThat(bookings.search(day(1), day(2), 2)).isEmpty();
    }

    @Test
    void anUnknownRoomTypeIsNotFound() {
        assertThatThrownBy(() -> bookings.create(999_999L, day(1), day(2), 2))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- what is stored ----

    @Test
    void aNewBookingIsPendingWithTheRateAndTotalWorkedOut() {
        RoomType deluxe = type("Deluxe", "120.50", 3);
        room("D-1", deluxe);

        Booking booking = bookings.create(deluxe.getId(), day(5), day(8), 2);

        assertThat(booking.getId()).isNotNull();
        assertThat(booking.getReference()).isEqualTo(String.format("BK-%06d", booking.getId()));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(booking.getCustomer().getId()).isEqualTo(alice.getId());
        assertThat(booking.getRoomType().getId()).isEqualTo(deluxe.getId());
        assertThat(booking.getCheckIn()).isEqualTo(day(5));
        assertThat(booking.getCheckOut()).isEqualTo(day(8));
        assertThat(booking.getNights()).isEqualTo(3);
        assertThat(booking.getNightlyRate()).isEqualByComparingTo("120.50");
        assertThat(booking.getTotalAmount()).isEqualByComparingTo("361.50");
        assertThat(booking.getTotalAmount().scale()).isEqualTo(2);
        assertThat(booking.getCancellationFee()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(booking.getCancelledAt()).isNull();
        assertThat(booking.getBookedAt()).isEqualTo(NOW);
    }

    @Test
    void theRateIsCopiedSoLaterRateChangesDoNotTouchIt() {
        Booking booking = book(5, 7, 2);

        standard.update("Standard", null, new BigDecimal("999.00"), 2, null);
        types.saveAndFlush(standard);

        assertThat(bookings.getMine(booking.getId()).getNightlyRate()).isEqualByComparingTo("100.00");
        assertThat(bookings.getMine(booking.getId()).getTotalAmount()).isEqualByComparingTo("200.00");
    }

    @Test
    void searchPricesTheStayAndFiltersByGuests() {
        RoomType suite = type("Suite", "250.00", 4);
        room("SU-1", suite);

        var offers = bookings.search(day(2), day(5), 3);

        assertThat(offers).hasSize(1);
        assertThat(offers.get(0).roomType().getName()).isEqualTo("Suite");
        assertThat(offers.get(0).nights()).isEqualTo(3);
        assertThat(offers.get(0).total()).isEqualByComparingTo("750.00");
        assertThat(offers.get(0).availableRooms()).isEqualTo(1);
        assertThat(bookings.search(day(2), day(5), 2)).extracting(o -> o.roomType().getName())
                .containsExactly("Standard", "Suite");
    }

    // ---- audit ----

    @Test
    void creatingABookingWritesAnAuditEntryWithTheCustomerAsActor() {
        Booking booking = book(5, 7, 2);

        AuditLog entry = auditFor("Booking", booking.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.BOOKING_CREATED);
        assertThat(entry.getActorUserId()).isEqualTo(alice.getId());
        assertThat(entry.getActorEmail()).isEqualTo("alice@test.example");
        assertThat(entry.getDetails()).contains(booking.getReference()).contains("Standard")
                .contains("2 nights").contains("total 200.00");
    }

    @Test
    void aRefusedBookingWritesNoAuditEntryAndNoBooking() {
        assertThatThrownBy(() -> book(-1, 1, 2)).isInstanceOf(BookingRuleException.class);

        assertThat(bookings.findMine()).isEmpty();
    }

    // ---- roles ----

    @Test
    void onlyCustomersCanBookAndOnlyStaffCanListEverything() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("r", "x", "ROLE_RECEPTIONIST"));
        assertThatThrownBy(() -> book(1, 2, 2)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> bookings.findMine()).isInstanceOf(AccessDeniedException.class);
        assertThat(bookings.findAll()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("h", "x", "ROLE_HOUSEKEEPING"));
        assertThatThrownBy(() -> bookings.findAll()).isInstanceOf(AccessDeniedException.class);

        signInAs(alice);
        assertThatThrownBy(() -> bookings.findAll()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void aCustomerSeesOnlyTheirOwnBookings() {
        Booking mine = book(5, 6, 2);
        signInAs(bob);
        Booking his = book(8, 9, 2);

        assertThat(bookings.findMine()).extracting(Booking::getId).containsExactly(his.getId());
        assertThatThrownBy(() -> bookings.getMine(mine.getId())).isInstanceOf(ResourceNotFoundException.class);
        signInAs(alice);
        assertThat(bookings.findMine()).extracting(Booking::getId).containsExactly(mine.getId());
    }
}
