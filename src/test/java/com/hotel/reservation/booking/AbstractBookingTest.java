package com.hotel.reservation.booking;

import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.security.AppUserDetails;

/**
 * Booking service tests. The clock is fixed at 09:30 on 10 June 2030 in the hotel's time zone
 * (Asia/Colombo, UTC+5:30), and each test starts signed in as a customer. Every test is rolled back.
 */
@SpringBootTest
@Transactional
abstract class AbstractBookingTest {

    static final Instant NOW = Instant.parse("2030-06-10T04:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2030, 6, 10);

    @Autowired
    protected BookingService bookings;
    @Autowired
    protected AuditService audit;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected RoomTypeRepository types;
    @Autowired
    protected RoomRepository rooms;
    @MockBean
    protected Clock clock;

    protected UserProfile alice;
    protected UserProfile bob;

    @BeforeEach
    void startAsAlice() {
        when(clock.instant()).thenReturn(NOW);
        alice = customer("alice@test.example");
        bob = customer("bob@test.example");
        signInAs(alice);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    protected void setNow(Instant now) {
        when(clock.instant()).thenReturn(now);
    }

    protected UserProfile customer(String email) {
        return users.save(new UserProfile("Test " + email, email, null, "not-a-real-hash", Role.CUSTOMER));
    }

    protected void signInAs(UserProfile user) {
        AppUserDetails principal = new AppUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }

    protected RoomType type(String name, String rate, int maxGuests) {
        return types.saveAndFlush(new RoomType(name, null, new BigDecimal(rate), maxGuests, null));
    }

    protected Room room(String number, RoomType type) {
        return rooms.saveAndFlush(new Room(number, 1, type));
    }

    /** A type with the given number of rooms, numbered from 1 within the type name. */
    protected RoomType typeWithRooms(String name, int roomCount) {
        RoomType type = type(name, "100.00", 2);
        for (int i = 1; i <= roomCount; i++) {
            room(name.charAt(0) + "-" + i, type);
        }
        return type;
    }

    protected static LocalDate day(int daysFromToday) {
        return TODAY.plusDays(daysFromToday);
    }

    /** Audit entries about one record, newest first. Reading the log is for admins, so this switches briefly. */
    protected List<AuditLog> auditFor(String entityType, Long entityId) {
        Authentication before = SecurityContextHolder.getContext().getAuthentication();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN"));
        try {
            return audit.latest(0).getContent().stream()
                    .filter(e -> entityType.equals(e.getEntityType()) && entityId.equals(e.getEntityId()))
                    .toList();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(before);
        }
    }
}
