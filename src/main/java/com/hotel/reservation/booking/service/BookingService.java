package com.hotel.reservation.booking.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.common.config.HotelProperties;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.common.security.CurrentActor;
import com.hotel.reservation.room.model.RoomStatus;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

/**
 * Search, availability, booking and cancellation (PRD 2.4). Payment is a later step: a new booking is
 * PENDING and {@link #confirm(Long)} is what Payment will call.
 *
 * <p>Rooms left for a room type and dates = active rooms that are AVAILABLE, minus the bookings of that
 * type that overlap the dates and still hold a room (see BookingRepository#countHoldingRooms).
 * Creating a booking locks the room type's row first, so two guests cannot take the last room.
 */
@Service
public class BookingService {

    private static final String CUSTOMER = "hasRole('CUSTOMER')";
    private static final String STAFF = "hasAnyRole('RECEPTIONIST','ADMIN')";
    private static final String SIGNED_IN = "hasAnyRole('CUSTOMER','RECEPTIONIST','ADMIN')";
    private static final long NO_BOOKING = -1L;

    private final BookingRepository bookings;
    private final RoomTypeRepository types;
    private final RoomRepository rooms;
    private final UserRepository users;
    private final AuditService audit;
    private final BookingProperties properties;
    private final HotelProperties hotel;
    private final Clock clock;

    BookingService(BookingRepository bookings, RoomTypeRepository types, RoomRepository rooms, UserRepository users,
            AuditService audit, BookingProperties properties, HotelProperties hotel, Clock clock) {
        this.bookings = bookings;
        this.types = types;
        this.rooms = rooms;
        this.users = users;
        this.audit = audit;
        this.properties = properties;
        this.hotel = hotel;
        this.clock = clock;
    }

    // ---- search and availability ----

    /**
     * The active room types that sleep this many guests, with the price for the stay and the rooms left.
     * A type with none left is still listed (availableRooms is 0) so the page can say so.
     */
    @PreAuthorize(CUSTOMER)
    @Transactional(readOnly = true)
    public List<RoomTypeOffer> search(LocalDate checkIn, LocalDate checkOut, int guests) {
        int nights = checkStay(checkIn, checkOut);
        checkGuests(guests, null);
        List<RoomTypeOffer> offers = new ArrayList<>();
        for (RoomType type : types.findByActiveTrueOrderByNameAsc()) {
            if (type.getMaxGuests() >= guests) {
                offers.add(offer(type, checkIn, checkOut, nights));
            }
        }
        return offers;
    }

    /** One room type for a stay, with every rule checked. Throws if it cannot be booked. */
    @PreAuthorize(CUSTOMER)
    @Transactional(readOnly = true)
    public RoomTypeOffer quote(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int guests) {
        int nights = checkStay(checkIn, checkOut);
        RoomType type = bookableType(find(roomTypeId));
        checkGuests(guests, type);
        RoomTypeOffer offer = offer(type, checkIn, checkOut, nights);
        if (!offer.isAvailable()) {
            throw soldOut(type);
        }
        return offer;
    }

    /** Rooms left of a type for the nights from check-in up to (not including) check-out. Never below 0. */
    @PreAuthorize(SIGNED_IN)
    @Transactional(readOnly = true)
    public int availableRooms(Long roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        return Math.max(0, freeRooms(find(roomTypeId), checkIn, checkOut, NO_BOOKING));
    }

    // ---- booking ----

    /** Books a room type for the signed-in customer. The booking starts PENDING. */
    @PreAuthorize(CUSTOMER)
    @Transactional
    public Booking create(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int guests) {
        int nights = checkStay(checkIn, checkOut);
        UserProfile customer = currentCustomer();
        // The lock is held until this transaction ends, so the count below cannot go stale.
        RoomType type = bookableType(types.findByIdForUpdate(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found")));
        checkGuests(guests, type);
        if (freeRooms(type, checkIn, checkOut, NO_BOOKING) <= 0) {
            throw soldOut(type);
        }
        Booking booking = bookings.saveAndFlush(new Booking(customer, type, checkIn, checkOut, guests, clock.instant()));
        record(AuditAction.BOOKING_CREATED, booking, "Created booking " + booking.getReference() + ": "
                + type.getName() + ", " + checkIn + " to " + checkOut + " (" + nights + " "
                + (nights == 1 ? "night" : "nights") + "), " + guests + " " + (guests == 1 ? "guest" : "guests")
                + ", total " + booking.getTotalAmount());
        return booking;
    }

    /**
     * Pending to confirmed. The Payment step calls this once a payment succeeds; there is no screen for it.
     * If the hold has run out in the meantime, the booking is confirmed only if a room is still free.
     */
    @Transactional
    public Booking confirm(Long bookingId) {
        Booking booking = bookings.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (booking.getStatus() == BookingStatus.PENDING && !booking.getBookedAt().isAfter(holdCutoff())) {
            RoomType type = types.findByIdForUpdate(booking.getRoomType().getId()).orElseThrow();
            if (freeRooms(type, booking.getCheckIn(), booking.getCheckOut(), booking.getId()) <= 0) {
                throw new BookingRuleException(null,
                        "The hold on this booking has run out and no room is left. Please book again.");
            }
        }
        booking.confirm();
        bookings.saveAndFlush(booking);
        record(AuditAction.BOOKING_CONFIRMED, booking, "Confirmed booking " + booking.getReference());
        return booking;
    }

    // ---- cancellation ----

    /** What cancelling the customer's own booking would cost right now. */
    @PreAuthorize(CUSTOMER)
    @Transactional(readOnly = true)
    public CancellationQuote quoteCancellation(Long bookingId) {
        return quoteFor(ownBooking(bookingId));
    }

    /** Cancels the customer's own pending or confirmed booking and records the fee. No money moves yet. */
    @PreAuthorize(CUSTOMER)
    @Transactional
    public Booking cancel(Long bookingId) {
        Booking booking = ownBooking(bookingId);
        CancellationQuote quote = quoteFor(booking);
        booking.cancel(clock.instant(), quote.fee());
        bookings.saveAndFlush(booking);
        record(AuditAction.BOOKING_CANCELLED, booking, "Cancelled booking " + booking.getReference() + ", fee "
                + quote.fee() + (quote.isFree() ? " (free cancellation)" : " (one night)"));
        return booking;
    }

    // ---- reading ----

    /** The customer's own booking. Someone else's booking looks the same as one that does not exist. */
    @PreAuthorize(CUSTOMER)
    @Transactional(readOnly = true)
    public Booking getMine(Long bookingId) {
        return ownBooking(bookingId);
    }

    @PreAuthorize(CUSTOMER)
    @Transactional(readOnly = true)
    public List<Booking> findMine() {
        return bookings.findByCustomerId(currentUserId());
    }

    /** Every booking, newest first, for the staff list. */
    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public List<Booking> findAll() {
        return bookings.findAllWithDetails();
    }

    // ---- rules ----

    private int checkStay(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null) {
            throw new BookingRuleException("checkIn", "Choose a check-in date.");
        }
        if (checkOut == null) {
            throw new BookingRuleException("checkOut", "Choose a check-out date.");
        }
        if (checkIn.isBefore(today())) {
            throw new BookingRuleException("checkIn", "The check-in date cannot be in the past.");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new BookingRuleException("checkOut", "The check-out date must be after the check-in date.");
        }
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights > properties.getMaxNights()) {
            throw new BookingRuleException("checkOut", "You can stay at most " + properties.getMaxNights()
                    + " nights. Choose an earlier check-out date.");
        }
        return (int) nights;
    }

    private void checkGuests(int guests, RoomType type) {
        if (guests < 1) {
            throw new BookingRuleException("guests", "Enter at least 1 guest.");
        }
        if (type != null && guests > type.getMaxGuests()) {
            throw new BookingRuleException("guests", "The " + type.getName() + " room sleeps at most "
                    + type.getMaxGuests() + (type.getMaxGuests() == 1 ? " guest." : " guests."));
        }
    }

    private RoomType bookableType(RoomType type) {
        if (!type.isActive()) {
            throw new BookingRuleException(null, "The " + type.getName() + " room cannot be booked at the moment.");
        }
        return type;
    }

    private static BookingRuleException soldOut(RoomType type) {
        return new BookingRuleException(null,
                "Sorry, there are no " + type.getName() + " rooms left for those dates.");
    }

    private RoomTypeOffer offer(RoomType type, LocalDate checkIn, LocalDate checkOut, int nights) {
        BigDecimal total = type.getNightlyRate().multiply(BigDecimal.valueOf(nights));
        return new RoomTypeOffer(type, nights, total, Math.max(0, freeRooms(type, checkIn, checkOut, NO_BOOKING)));
    }

    /** Rooms that can be booked minus bookings holding a room; may be negative if rooms were taken out of service. */
    private int freeRooms(RoomType type, LocalDate checkIn, LocalDate checkOut, long excludeBookingId) {
        long usable = rooms.countByRoomTypeAndActiveTrueAndStatus(type, RoomStatus.AVAILABLE);
        long taken = bookings.countHoldingRooms(type.getId(), checkIn, checkOut, holdCutoff(), excludeBookingId);
        return (int) (usable - taken);
    }

    private CancellationQuote quoteFor(Booking booking) {
        if (!booking.isCancellable()) {
            throw new BookingRuleException(null,
                    "This booking is already " + booking.getStatus().getLabel().toLowerCase() + ".");
        }
        ZonedDateTime freeUntil = booking.getCheckIn().atTime(properties.getCheckinTime()).atZone(zone()).minusHours(24);
        boolean free = !clock.instant().isAfter(freeUntil.toInstant());
        BigDecimal fee = free ? BigDecimal.ZERO.setScale(2) : booking.getNightlyRate();
        return new CancellationQuote(booking, fee, freeUntil);
    }

    // ---- helpers ----

    private RoomType find(Long id) {
        return types.findById(id).orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
    }

    private Booking ownBooking(Long bookingId) {
        Long me = currentUserId();
        return bookings.findWithDetailsById(bookingId)
                .filter(b -> b.getCustomer().getId().equals(me))
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private Long currentUserId() {
        Long id = CurrentActor.current().userId();
        if (id == null) {
            throw new AccessDeniedException("Sign in to continue");
        }
        return id;
    }

    private UserProfile currentCustomer() {
        return users.findById(currentUserId()).orElseThrow(() -> new AccessDeniedException("Sign in to continue"));
    }

    private void record(AuditAction action, Booking booking, String details) {
        CurrentActor actor = CurrentActor.current();
        audit.record(action, actor.userId(), actor.email(), "Booking", booking.getId(), details);
    }

    /** A pending booking made at or before this moment no longer holds its room. */
    private Instant holdCutoff() {
        return clock.instant().minus(properties.getHoldMinutes(), ChronoUnit.MINUTES);
    }

    private LocalDate today() {
        return clock.instant().atZone(zone()).toLocalDate();
    }

    private ZoneId zone() {
        String zone = hotel.getTimeZone();
        return zone == null || zone.isBlank() ? ZoneOffset.UTC : ZoneId.of(zone);
    }
}
