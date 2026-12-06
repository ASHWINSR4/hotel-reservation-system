package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hotel.reservation.booking.service.BookingRuleException;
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
 * Many customers book the last rooms at the same moment. This test really commits, in separate
 * transactions on separate threads, so it is not @Transactional and it removes its own rows afterwards.
 */
@SpringBootTest
class BookingConcurrencyTest {

    private static final int ROOMS = 2;
    private static final int CUSTOMERS = 8;
    private static final LocalDate CHECK_IN = LocalDate.now(ZoneId.of("Asia/Colombo")).plusDays(20);

    @Autowired
    private BookingService bookings;
    @Autowired
    private UserRepository users;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private JdbcTemplate jdbc;

    private RoomType type;
    private final List<UserProfile> customers = new ArrayList<>();
    private long lastAuditIdBefore;

    @BeforeEach
    void createRoomsAndCustomers() {
        lastAuditIdBefore = jdbc.queryForObject("select coalesce(max(id), 0) from audit_log", Long.class);
        type = types.saveAndFlush(new RoomType("Concurrency", null, new BigDecimal("100.00"), 2, null));
        for (int i = 1; i <= ROOMS; i++) {
            rooms.saveAndFlush(new Room("CC-" + i, 1, type));
        }
        for (int i = 1; i <= CUSTOMERS; i++) {
            customers.add(users.save(new UserProfile("Guest " + i, "guest" + i + "@concurrency.example", null,
                    "not-a-real-hash", Role.CUSTOMER)));
        }
    }

    @AfterEach
    void removeEverythingTheTestCreated() {
        jdbc.update("delete from booking where room_type_id = ?", type.getId());
        jdbc.update("delete from room where room_type_id = ?", type.getId());
        jdbc.update("delete from room_type where id = ?", type.getId());
        jdbc.update("delete from user_profile where email like '%@concurrency.example'");
        jdbc.update("delete from audit_log where id > ?", lastAuditIdBefore);
    }

    @Test
    void neverMoreBookingsThanRooms() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS);
        CountDownLatch ready = new CountDownLatch(CUSTOMERS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (UserProfile customer : customers) {
                results.add(pool.submit(() -> {
                    AppUserDetails principal = new AppUserDetails(customer);
                    SecurityContextHolder.getContext().setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(principal, null,
                                    principal.getAuthorities()));
                    try {
                        ready.countDown();
                        go.await();
                        bookings.create(type.getId(), CHECK_IN, CHECK_IN.plusDays(2), 2);
                        return true;
                    } catch (BookingRuleException soldOut) {
                        return false;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            assertThat(ready.await(30, TimeUnit.SECONDS)).isTrue();
            go.countDown();

            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get(60, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }

            assertThat(succeeded).isEqualTo(ROOMS);
            Integer stored = jdbc.queryForObject("select count(*) from booking where room_type_id = ?", Integer.class,
                    type.getId());
            assertThat(stored).isEqualTo(ROOMS);
        } finally {
            pool.shutdownNow();
        }
    }
}
