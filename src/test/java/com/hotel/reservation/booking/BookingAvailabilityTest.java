package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.service.BookingRuleException;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;

/** Rooms left = bookable rooms minus bookings that overlap the dates and still hold a room. */
class BookingAvailabilityTest extends AbstractBookingTest {

    private int left(RoomType type, int from, int to) {
        return bookings.availableRooms(type.getId(), day(from), day(to));
    }

    // ---- overlap ----

    @Test
    void withNoBookingsEveryUsableRoomIsFree() {
        RoomType type = typeWithRooms("Standard", 3);

        assertThat(left(type, 1, 3)).isEqualTo(3);
    }

    /** One booking holds nights 10 and 11 (check-in on day 10, check-out on day 12). */
    @ParameterizedTest(name = "stay {0} to {1} leaves {2} room(s)")
    @CsvSource({
        // before and after, touching but not overlapping: the guest leaves the morning the next one arrives
        "7, 10, 1", "8, 10, 1", "12, 14, 1", "12, 13, 1",
        // overlapping in every way
        "9, 11, 0", "11, 13, 0", "10, 12, 0", "11, 12, 0", "10, 11, 0", "9, 13, 0", "9, 20, 0",
        // one night either side
        "9, 10, 1", "12, 13, 1", "11, 12, 0"
    })
    void sameDayCheckOutAndCheckInDoNotOverlap(int from, int to, int expectedLeft) {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(10), day(12), 2);

        assertThat(left(type, from, to)).isEqualTo(expectedLeft);
    }

    @Test
    void aBookingCanStartTheDayAnotherEnds() {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(10), day(12), 2);
        signInAs(bob);

        Booking next = bookings.create(type.getId(), day(12), day(14), 2);

        assertThat(next.getCheckIn()).isEqualTo(day(12));
    }

    @Test
    void aStayInsideAnotherStillUsesARoom() {
        RoomType type = typeWithRooms("Standard", 2);
        bookings.create(type.getId(), day(10), day(20), 2);

        assertThat(left(type, 12, 14)).isEqualTo(1);
    }

    @Test
    void severalOverlappingBookingsAddUp() {
        RoomType type = typeWithRooms("Standard", 3);
        bookings.create(type.getId(), day(10), day(12), 2);
        bookings.create(type.getId(), day(11), day(13), 2);

        assertThat(left(type, 11, 12)).isEqualTo(1);
        assertThat(left(type, 10, 11)).isEqualTo(2);
        assertThat(left(type, 12, 13)).isEqualTo(2);
    }

    @Test
    void otherRoomTypesAreNotAffected() {
        RoomType standard = typeWithRooms("Standard", 1);
        RoomType deluxe = typeWithRooms("Deluxe", 1);
        bookings.create(standard.getId(), day(10), day(12), 2);

        assertThat(left(standard, 10, 12)).isZero();
        assertThat(left(deluxe, 10, 12)).isEqualTo(1);
    }

    // ---- rooms that do not count ----

    @Test
    void deactivatedRoomsAreNotCounted() {
        RoomType type = typeWithRooms("Standard", 3);
        Room gone = rooms.findAllWithType().get(0);
        gone.deactivate();
        rooms.saveAndFlush(gone);

        assertThat(left(type, 1, 3)).isEqualTo(2);
    }

    @Test
    void outOfServiceRoomsAreNotCounted() {
        RoomType type = typeWithRooms("Standard", 3);
        Room broken = rooms.findAllWithType().get(0);
        broken.markOutOfService();
        rooms.saveAndFlush(broken);

        assertThat(left(type, 1, 3)).isEqualTo(2);
    }

    @Test
    void aTypeWithNoUsableRoomsIsNotAvailable() {
        RoomType type = typeWithRooms("Standard", 1);
        Room only = rooms.findAllWithType().get(0);
        only.markOutOfService();
        rooms.saveAndFlush(only);

        assertThat(left(type, 1, 3)).isZero();
        assertThat(bookings.search(day(1), day(3), 2)).singleElement()
                .satisfies(o -> assertThat(o.isAvailable()).isFalse());
        assertThatThrownBy(() -> bookings.create(type.getId(), day(1), day(3), 2))
                .isInstanceOf(BookingRuleException.class).hasMessageContaining("no Standard rooms left");
    }

    @Test
    void takingARoomOutOfServiceNeverShowsNegativeAvailability() {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(1), day(3), 2);
        Room only = rooms.findAllWithType().get(0);
        only.markOutOfService();
        rooms.saveAndFlush(only);

        assertThat(left(type, 1, 3)).isZero();
    }

    // ---- holds ----

    @Test
    void aPendingBookingHoldsItsRoomForThirtyMinutes() {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(10), day(12), 2);

        setNow(NOW.plus(Duration.ofMinutes(29)));
        assertThat(left(type, 10, 12)).isZero();
    }

    @Test
    void anExpiredPendingHoldNoLongerCountsAndTheRoomCanBeBookedAgain() {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(10), day(12), 2);

        setNow(NOW.plus(Duration.ofMinutes(31)));
        assertThat(left(type, 10, 12)).isEqualTo(1);

        signInAs(bob);
        assertThat(bookings.create(type.getId(), day(10), day(12), 2).getId()).isNotNull();
    }

    @Test
    void aConfirmedBookingKeepsItsRoomWhateverTheTime() {
        RoomType type = typeWithRooms("Standard", 1);
        Booking booking = bookings.create(type.getId(), day(10), day(12), 2);
        bookings.confirm(booking.getId());

        setNow(NOW.plus(Duration.ofHours(5)));
        assertThat(left(type, 10, 12)).isZero();
    }

    @Test
    void aCancelledBookingReleasesItsRoom() {
        RoomType type = typeWithRooms("Standard", 1);
        Booking booking = bookings.create(type.getId(), day(10), day(12), 2);
        assertThat(left(type, 10, 12)).isZero();

        bookings.cancel(booking.getId());

        assertThat(left(type, 10, 12)).isEqualTo(1);
    }

    // ---- overbooking ----

    @Test
    void theLastRoomCannotBeTakenTwice() {
        RoomType type = typeWithRooms("Standard", 2);
        bookings.create(type.getId(), day(10), day(12), 2);
        signInAs(bob);
        bookings.create(type.getId(), day(11), day(13), 2);

        signInAs(customer("carol@test.example"));
        assertThatThrownBy(() -> bookings.create(type.getId(), day(11), day(12), 2))
                .isInstanceOf(BookingRuleException.class)
                .hasMessage("Sorry, there are no Standard rooms left for those dates.");
        assertThat(bookings.findMine()).isEmpty();
        assertThat(left(type, 10, 11)).isEqualTo(1);
    }

    @Test
    void quoteRefusesASoldOutType() {
        RoomType type = typeWithRooms("Standard", 1);
        bookings.create(type.getId(), day(10), day(12), 2);

        assertThatThrownBy(() -> bookings.quote(type.getId(), day(10), day(12), 2))
                .isInstanceOf(BookingRuleException.class);
        assertThat(bookings.quote(type.getId(), day(12), day(13), 2).availableRooms()).isEqualTo(1);
    }
}
