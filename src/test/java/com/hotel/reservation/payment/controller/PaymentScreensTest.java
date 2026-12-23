package com.hotel.reservation.payment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.model.PaymentStatus;
import com.hotel.reservation.payment.repository.PaymentRepository;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.security.AppUserDetails;

/**
 * The payment screens, with the real clock like the booking screens tests. Only simulated tokens are used:
 * the tests never send a card number.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PaymentScreensTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Colombo"));

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository payments;

    private UserProfile alice;
    private UserProfile bob;
    private Booking mine;

    @BeforeEach
    void setUp() {
        alice = users.save(new UserProfile("Alice Guest", "alice@test.example", null, "x-hash", Role.CUSTOMER));
        bob = users.save(new UserProfile("Bob Guest", "bob@test.example", null, "x-hash", Role.CUSTOMER));
        RoomType standard = types.saveAndFlush(
                new RoomType("Standard", "A calm room.", new BigDecimal("100.00"), 2, "Wi-Fi"));
        rooms.saveAndFlush(new Room("101", 1, standard));
        mine = bookingRepository.saveAndFlush(new Booking(alice, standard, TODAY.plusDays(5), TODAY.plusDays(7), 2,
                Instant.now()));
    }

    private static RequestPostProcessor as(UserProfile profile) {
        return user(new AppUserDetails(profile));
    }

    private static RequestPostProcessor as(Role role) {
        return user(new AppUserDetails(new UserProfile("Staff Person", "staff@test.example", null, "x", role)));
    }

    @Test
    void thePayPageIsShownForMyPendingBooking() throws Exception {
        mvc.perform(get("/bookings/" + mine.getId() + "/pay").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(view().name("payment-pay"))
                .andExpect(content().string(containsString(mine.getReference())))
                .andExpect(content().string(containsString("name=\"idempotencyKey\"")))
                .andExpect(content().string(containsString("value=\"CARD\"")))
                .andExpect(content().string(containsString("value=\"PAYPAL\"")))
                .andExpect(content().string(containsString("value=\"PAY_AT_HOTEL\"")))
                .andExpect(content().string(containsString("Simulate a declined payment")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void eachTimeThePayPageIsOpenedItHasANewKey() throws Exception {
        String first = mvc.perform(get("/bookings/" + mine.getId() + "/pay").with(as(alice)))
                .andReturn().getResponse().getContentAsString();
        String second = mvc.perform(get("/bookings/" + mine.getId() + "/pay").with(as(alice)))
                .andReturn().getResponse().getContentAsString();

        assertThat(keyIn(first)).isNotEqualTo(keyIn(second));
    }

    @Test
    void anotherCustomersBookingIsNotFound() throws Exception {
        mvc.perform(get("/bookings/" + mine.getId() + "/pay").with(as(bob))).andExpect(status().isNotFound());
        mvc.perform(post("/bookings/" + mine.getId() + "/pay").with(as(bob)).with(csrf())
                        .param("method", "CARD").param("idempotencyKey", "bob-key"))
                .andExpect(status().isNotFound());
        assertThat(payments.findByBookingIdOrderByIdAsc(mine.getId())).isEmpty();
    }

    @Test
    void aBookingThatIsNotPendingSendsTheCustomerBackToTheBookingPage() throws Exception {
        mine.cancel(Instant.now(), BigDecimal.ZERO);
        bookingRepository.saveAndFlush(mine);

        mvc.perform(get("/bookings/" + mine.getId() + "/pay").with(as(alice)))
                .andExpect(redirectedUrl("/bookings/" + mine.getId()))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void aSuccessfulCardPaymentRedirectsToTheBookingPage() throws Exception {
        mvc.perform(post("/bookings/" + mine.getId() + "/pay").with(as(alice)).with(csrf())
                        .param("method", "CARD").param("idempotencyKey", "key-1"))
                .andExpect(redirectedUrl("/bookings/" + mine.getId() + "?paid"))
                .andExpect(flash().attributeExists("message"));

        assertThat(bookingRepository.findWithDetailsById(mine.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CONFIRMED);
        mvc.perform(get("/bookings/" + mine.getId()).with(as(alice)))
                .andExpect(content().string(containsString("Outstanding")))
                .andExpect(content().string(containsString("Succeeded")));
    }

    @Test
    void payAtHotelRedirectsToTheBookingPage() throws Exception {
        mvc.perform(post("/bookings/" + mine.getId() + "/pay").with(as(alice)).with(csrf())
                        .param("method", "PAY_AT_HOTEL").param("idempotencyKey", "key-1"))
                .andExpect(redirectedUrl("/bookings/" + mine.getId() + "?paid"));
    }

    @Test
    void aDeclinedPaymentRedirectsToTheFailedPageWhichShowsTheReason() throws Exception {
        mvc.perform(post("/bookings/" + mine.getId() + "/pay").with(as(alice)).with(csrf())
                        .param("method", "CARD").param("idempotencyKey", "key-1")
                        .param("simulateDecline", "true"))
                .andExpect(redirectedUrl("/bookings/" + mine.getId() + "/pay-failed"));

        List<Payment> rows = payments.findByBookingIdOrderByIdAsc(mine.getId());
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStatus()).isEqualTo(PaymentStatus.FAILED);
        mvc.perform(get("/bookings/" + mine.getId() + "/pay-failed").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The card was declined.")))
                .andExpect(content().string(containsString("/bookings/" + mine.getId() + "/pay\"")));
    }

    @Test
    void theFailedPageNeedsAFailedPayment() throws Exception {
        mvc.perform(get("/bookings/" + mine.getId() + "/pay-failed").with(as(alice)))
                .andExpect(redirectedUrl("/bookings/" + mine.getId()));
    }

    @Test
    void thePaymentPostNeedsACsrfToken() throws Exception {
        mvc.perform(post("/bookings/" + mine.getId() + "/pay").with(as(alice))
                        .param("method", "CARD").param("idempotencyKey", "key-1"))
                .andExpect(redirectedUrl("/login?expired"));
        assertThat(payments.findByBookingIdOrderByIdAsc(mine.getId())).isEmpty();
    }

    @Test
    void staffAndVisitorsCannotUseThePaymentScreens() throws Exception {
        String pay = "/bookings/" + mine.getId() + "/pay";
        mvc.perform(get(pay).with(as(Role.RECEPTIONIST))).andExpect(status().isForbidden());
        mvc.perform(get(pay).with(as(Role.ADMIN))).andExpect(status().isForbidden());
        mvc.perform(post(pay).with(as(Role.RECEPTIONIST)).with(csrf())
                        .param("method", "CARD").param("idempotencyKey", "k"))
                .andExpect(status().isForbidden());
        mvc.perform(get(pay)).andExpect(status().is3xxRedirection());
    }

    private static String keyIn(String html) {
        int at = html.indexOf("name=\"idempotencyKey\"");
        int value = html.indexOf("value=\"", at) + "value=\"".length();
        return html.substring(value, html.indexOf('"', value));
    }
}
