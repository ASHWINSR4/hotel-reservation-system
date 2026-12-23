package com.hotel.reservation.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.repository.BookingRepository;
import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.service.PaymentService;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.security.AppUserDetails;

/**
 * The customer and staff pages, with the real clock: dates are counted from today in the hotel's
 * time zone, so the tests do not depend on when they run.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookingScreensTest {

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
    private PasswordEncoder encoder;
    @Autowired
    private PaymentService paymentService;

    private UserProfile alice;
    private UserProfile bob;
    private RoomType standard;

    @BeforeEach
    void setUp() {
        alice = users.save(new UserProfile("Alice Guest", "alice@test.example", null, "x-hash", Role.CUSTOMER));
        bob = users.save(new UserProfile("Bob Guest", "bob@test.example", null, "x-hash", Role.CUSTOMER));
        standard = types.saveAndFlush(
                new RoomType("Standard", "A calm room.", new BigDecimal("100.00"), 2, "Wi-Fi, air conditioning"));
        rooms.saveAndFlush(new Room("101", 1, standard));
    }

    private static RequestPostProcessor as(UserProfile profile) {
        return user(new AppUserDetails(profile));
    }

    private static RequestPostProcessor as(Role role) {
        return user(new AppUserDetails(new UserProfile("Staff Person", "staff@test.example", null, "x", role)));
    }

    private static String day(int n) {
        return TODAY.plusDays(n).toString();
    }

    private Booking save(UserProfile who, int from, int to) {
        return bookingRepository.saveAndFlush(new Booking(who, standard, TODAY.plusDays(from), TODAY.plusDays(to), 2,
                java.time.Instant.now()));
    }

    private ResultActions search(UserProfile who, String in, String out, String guests) throws Exception {
        return mvc.perform(get("/bookings/search").with(as(who)).param("checkIn", in).param("checkOut", out)
                .param("guests", guests));
    }

    // ---- who may open what ----

    @Test
    void visitorsAreSentToSignInFromEveryBookingPage() throws Exception {
        for (String url : new String[] { "/bookings", "/bookings/search", "/bookings/review", "/bookings/1",
                "/bookings/1/cancel", "/staff/bookings" }) {
            mvc.perform(get(url)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("http://localhost/login"));
        }
        mvc.perform(post("/bookings").with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void customersOnlyForTheBookingPagesAndStaffOnlyForTheStaffList() throws Exception {
        for (Role role : new Role[] { Role.RECEPTIONIST, Role.ADMIN, Role.HOUSEKEEPING }) {
            mvc.perform(get("/bookings").with(as(role))).andExpect(status().isForbidden());
            mvc.perform(get("/bookings/search").with(as(role))).andExpect(status().isForbidden());
            mvc.perform(post("/bookings").with(as(role)).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(get("/staff/bookings").with(as(alice))).andExpect(status().isForbidden());
        mvc.perform(get("/staff/bookings").with(as(Role.HOUSEKEEPING))).andExpect(status().isForbidden());
        mvc.perform(get("/staff/bookings").with(as(Role.RECEPTIONIST))).andExpect(status().isOk());
        mvc.perform(get("/staff/bookings").with(as(Role.ADMIN))).andExpect(status().isOk());
    }

    @Test
    void bookingPostsNeedACsrfToken() throws Exception {
        mvc.perform(post("/bookings").with(as(alice)).param("roomTypeId", standard.getId().toString())
                        .param("checkIn", day(5)).param("checkOut", day(7)).param("guests", "2"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?expired"));
        assertThat(bookingRepository.count()).isZero();
    }

    // ---- home and search ----

    @Test
    void homeShowsTheSearchFormToCustomersOnly() throws Exception {
        mvc.perform(get("/").with(as(alice)))
                .andExpect(content().string(containsString("action=\"/bookings/search\"")))
                .andExpect(content().string(containsString("href=\"/bookings\"")));
        mvc.perform(get("/")).andExpect(content().string(not(containsString("action=\"/bookings/search\""))));
        mvc.perform(get("/").with(as(Role.RECEPTIONIST)))
                .andExpect(content().string(not(containsString("action=\"/bookings/search\""))));
    }

    @Test
    void searchShowsTheEmptyFormWithoutResults() throws Exception {
        mvc.perform(get("/bookings/search").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(view().name("booking-search"))
                .andExpect(model().attributeDoesNotExist("offers"))
                .andExpect(content().string(not(containsString("Please check the highlighted fields"))));
    }

    @Test
    void resultsListTheRoomTypeWithPriceTotalAndABookButton() throws Exception {
        search(alice, day(5), day(8), "2")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Standard")))
                .andExpect(content().string(containsString("A calm room.")))
                .andExpect(content().string(containsString("Wi-Fi, air conditioning")))
                .andExpect(content().string(containsString("300.00")))
                .andExpect(content().string(containsString("for 3 nights, 100.00 a night")))
                .andExpect(content().string(containsString("/bookings/review?roomTypeId=" + standard.getId()
                        + "&amp;checkIn=" + day(5) + "&amp;checkOut=" + day(8) + "&amp;guests=2")))
                .andExpect(content().string(not(containsString("Not available"))));
    }

    @Test
    void aFullyBookedTypeSaysNotAvailable() throws Exception {
        save(bob, 5, 8);

        search(alice, day(6), day(7), "2")
                .andExpect(content().string(containsString("Not available")))
                .andExpect(content().string(not(containsString("/bookings/review"))));
        search(alice, day(8), day(9), "2")
                .andExpect(content().string(not(containsString("Not available"))))
                .andExpect(content().string(containsString("/bookings/review")));
    }

    @Test
    void typesThatCannotSleepTheGuestsAreLeftOut() throws Exception {
        search(alice, day(5), day(6), "3")
                .andExpect(content().string(containsString("No room type sleeps that many guests")))
                .andExpect(content().string(not(containsString("/bookings/review"))));
    }

    @Test
    void searchShowsFriendlyMessagesForBadInput() throws Exception {
        search(alice, day(-2), day(1), "2")
                .andExpect(model().attributeHasFieldErrors("form", "checkIn"))
                .andExpect(content().string(containsString("The check-in date cannot be in the past.")))
                .andExpect(content().string(containsString("Please check the highlighted fields.")));
        search(alice, day(3), day(3), "2")
                .andExpect(content().string(containsString("The check-out date must be after the check-in date.")));
        search(alice, day(1), day(40), "2")
                .andExpect(content().string(containsString("You can stay at most 30 nights.")));
        search(alice, "not-a-date", day(3), "2")
                .andExpect(content().string(containsString("Enter a valid date.")))
                .andExpect(content().string(not(containsString("Choose a check-in date."))));
        search(alice, day(1), day(2), "0")
                .andExpect(content().string(containsString("Enter at least 1 guest.")));
        search(alice, day(1), day(2), "many")
                .andExpect(content().string(containsString("Enter a whole number.")));
        mvc.perform(get("/bookings/search").with(as(alice)).param("guests", "2"))
                .andExpect(content().string(containsString("Choose a check-in date.")))
                .andExpect(content().string(containsString("Choose a check-out date.")));
    }

    // ---- review and booking ----

    @Test
    void reviewShowsDatesGuestsRateAndTotal() throws Exception {
        mvc.perform(get("/bookings/review").with(as(alice)).param("roomTypeId", standard.getId().toString())
                        .param("checkIn", day(5)).param("checkOut", day(7)).param("guests", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking-review"))
                .andExpect(content().string(containsString("Standard")))
                .andExpect(content().string(containsString("200.00")))
                .andExpect(content().string(containsString("100.00")))
                .andExpect(content().string(containsString("Confirm booking")))
                .andExpect(content().string(containsString("name=\"roomTypeId\"")));
        assertThat(bookingRepository.count()).isZero();
    }

    @Test
    void reviewSendsBadRequestsBackToTheSearchWithAMessage() throws Exception {
        mvc.perform(get("/bookings/review").with(as(alice)).param("roomTypeId", standard.getId().toString())
                        .param("checkIn", day(-1)).param("checkOut", day(2)).param("guests", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));
        mvc.perform(get("/bookings/review").with(as(alice)).param("checkIn", day(1)).param("checkOut", day(2))
                        .param("guests", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Please check the room, dates and guests and try again."));
    }

    @Test
    void confirmingCreatesAPendingBookingAndShowsItsReference() throws Exception {
        String location = mvc.perform(post("/bookings").with(as(alice)).with(csrf())
                        .param("roomTypeId", standard.getId().toString()).param("checkIn", day(5))
                        .param("checkOut", day(7)).param("guests", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/bookings/*?created"))
                .andReturn().getResponse().getRedirectedUrl();

        Booking booking = bookingRepository.findByCustomerId(alice.getId()).get(0);
        assertThat(location).isEqualTo("/bookings/" + booking.getId() + "?created");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);

        // MockMvc reads "?created" as no value at all; a real browser sends an empty one.
        mvc.perform(get("/bookings/" + booking.getId()).param("created", "").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your booking reference is")))
                .andExpect(content().string(containsString(booking.getReference())))
                .andExpect(content().string(containsString("Pending")))
                .andExpect(content().string(containsString("Cancel booking")));
    }

    @Test
    void thePriceCannotBeSetByTheRequest() throws Exception {
        mvc.perform(post("/bookings").with(as(alice)).with(csrf())
                .param("roomTypeId", standard.getId().toString()).param("checkIn", day(5)).param("checkOut", day(7))
                .param("guests", "2").param("totalAmount", "1.00").param("nightlyRate", "0.01")
                .param("status", "CONFIRMED").param("nights", "1"));

        Booking booking = bookingRepository.findByCustomerId(alice.getId()).get(0);
        assertThat(booking.getTotalAmount()).isEqualByComparingTo("200.00");
        assertThat(booking.getNightlyRate()).isEqualByComparingTo("100.00");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void theLastRoomGoesToTheFirstCustomerAndTheSecondSeesAMessage() throws Exception {
        save(bob, 5, 7);

        mvc.perform(post("/bookings").with(as(alice)).with(csrf())
                        .param("roomTypeId", standard.getId().toString()).param("checkIn", day(6))
                        .param("checkOut", day(8)).param("guests", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Sorry, there are no Standard rooms left for those dates."));
        assertThat(bookingRepository.findByCustomerId(alice.getId())).isEmpty();
    }

    // ---- my bookings ----

    @Test
    void myBookingsListsOnlyMyOwn() throws Exception {
        Booking mine = save(alice, 5, 7);
        Booking his = save(bob, 10, 12);

        mvc.perform(get("/bookings").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(mine.getReference())))
                .andExpect(content().string(not(containsString(his.getReference()))))
                .andExpect(content().string(containsString("Pending")))
                .andExpect(content().string(containsString("/bookings/" + mine.getId() + "/cancel")));
    }

    @Test
    void anEmptyListInvitesTheCustomerToSearch() throws Exception {
        mvc.perform(get("/bookings").with(as(alice)))
                .andExpect(content().string(containsString("You have no bookings yet.")));
    }

    @Test
    void aCustomerCannotOpenOrCancelAnotherCustomersBooking() throws Exception {
        Booking his = save(bob, 5, 7);

        mvc.perform(get("/bookings/" + his.getId()).with(as(alice))).andExpect(status().isNotFound());
        mvc.perform(get("/bookings/" + his.getId() + "/cancel").with(as(alice))).andExpect(status().isNotFound());
        mvc.perform(post("/bookings/" + his.getId() + "/cancel").with(as(alice)).with(csrf())
                .param("expectedFee", "0.00")).andExpect(status().isNotFound());

        assertThat(bookingRepository.findWithDetailsById(his.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.PENDING);
        mvc.perform(get("/bookings/" + his.getId()).with(as(bob))).andExpect(status().isOk());
    }

    // ---- cancelling ----

    @Test
    void theCancelPageShowsTheFeeBeforeAnythingHappens() throws Exception {
        Booking mine = save(alice, 5, 7);

        mvc.perform(get("/bookings/" + mine.getId() + "/cancel").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cancel this booking?")))
                .andExpect(content().string(containsString("Cancelling is free until")))
                .andExpect(content().string(containsString("0.00")))
                .andExpect(content().string(containsString("name=\"expectedFee\" value=\"0.00\"")));
        assertThat(bookingRepository.findWithDetailsById(mine.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void aBookingThatStartsSoonCostsOneNightToCancel() throws Exception {
        Booking soon = save(alice, 0, 2);

        mvc.perform(get("/bookings/" + soon.getId() + "/cancel").with(as(alice)))
                .andExpect(content().string(containsString("so cancelling now costs one night")))
                .andExpect(content().string(containsString("name=\"expectedFee\" value=\"100.00\"")));
    }

    @Test
    void confirmingTheCancellationRecordsIt() throws Exception {
        Booking mine = save(alice, 5, 7);

        mvc.perform(post("/bookings/" + mine.getId() + "/cancel").with(as(alice)).with(csrf())
                        .param("expectedFee", "0.00"))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attribute("message",
                        "Booking " + mine.getReference() + " was cancelled. There is no cancellation fee."));

        Booking saved = bookingRepository.findWithDetailsById(mine.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(saved.getCancelledAt()).isNotNull();
        mvc.perform(get("/bookings/" + mine.getId()).with(as(alice)))
                .andExpect(content().string(containsString("Cancelled")))
                .andExpect(content().string(not(containsString("Cancel booking"))));
    }

    @Test
    void cancellingAPaidBookingRefundsItAndSaysSo() throws Exception {
        Booking mine = save(alice, 5, 7);
        AppUserDetails principal = new AppUserDetails(alice);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        try {
            paymentService.pay(mine.getId(), PaymentMethod.CARD, "screen-key-1", "tok_visa");
        } finally {
            SecurityContextHolder.clearContext();
        }

        mvc.perform(post("/bookings/" + mine.getId() + "/cancel").with(as(alice)).with(csrf())
                        .param("expectedFee", "0.00"))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attribute("message", "Booking " + mine.getReference()
                        + " was cancelled. There is no cancellation fee. Refunded: 200.00."));
    }

    @Test
    void aLateCancellationShowsAndRecordsTheFee() throws Exception {
        Booking soon = save(alice, 0, 2);

        mvc.perform(post("/bookings/" + soon.getId() + "/cancel").with(as(alice)).with(csrf())
                        .param("expectedFee", "100.00"))
                .andExpect(flash().attribute("message",
                        "Booking " + soon.getReference() + " was cancelled. Cancellation fee: 100.00."));
        assertThat(bookingRepository.findWithDetailsById(soon.getId()).orElseThrow().getCancellationFee())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void ifTheFeeChangedSinceItWasShownNothingIsCancelled() throws Exception {
        Booking soon = save(alice, 0, 2);

        mvc.perform(post("/bookings/" + soon.getId() + "/cancel").with(as(alice)).with(csrf())
                        .param("expectedFee", "0.00"))
                .andExpect(redirectedUrl("/bookings/" + soon.getId() + "/cancel"))
                .andExpect(flash().attribute("error",
                        "The cancellation fee is now 100.00. Please check it and confirm again."));
        mvc.perform(post("/bookings/" + soon.getId() + "/cancel").with(as(alice)).with(csrf()))
                .andExpect(redirectedUrl("/bookings/" + soon.getId() + "/cancel"));
        assertThat(bookingRepository.findWithDetailsById(soon.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void anAlreadyCancelledBookingGivesAFriendlyMessage() throws Exception {
        Booking mine = save(alice, 5, 7);
        mine.cancel(java.time.Instant.now(), BigDecimal.ZERO);
        bookingRepository.saveAndFlush(mine);

        mvc.perform(get("/bookings/" + mine.getId() + "/cancel").with(as(alice)))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attribute("error", "This booking is already cancelled."));
    }

    @Test
    void cancellationPostsNeedACsrfToken() throws Exception {
        Booking mine = save(alice, 5, 7);

        mvc.perform(post("/bookings/" + mine.getId() + "/cancel").with(as(alice)).param("expectedFee", "0.00"))
                .andExpect(redirectedUrl("/login?expired"));
        assertThat(bookingRepository.findWithDetailsById(mine.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.PENDING);
    }

    // ---- the staff list ----

    @Test
    void staffSeeEveryBookingButCannotChangeAnything() throws Exception {
        Booking first = save(alice, 5, 7);
        Booking second = save(bob, 10, 12);

        String page = mvc.perform(get("/staff/bookings").with(as(Role.RECEPTIONIST)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).contains(first.getReference()).contains(second.getReference())
                .contains("Alice Guest").contains("alice@test.example").contains("Bob Guest")
                .contains("Standard").contains("200.00");
        assertThat(page.indexOf(second.getReference())).isLessThan(page.indexOf(first.getReference()));
        assertThat(page).doesNotContain("/cancel").doesNotContain("<form method=\"post\"");
        mvc.perform(post("/staff/bookings").with(as(Role.RECEPTIONIST)).with(csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void theStaffPagesAreLinked() throws Exception {
        mvc.perform(get("/staff").with(as(Role.RECEPTIONIST)))
                .andExpect(content().string(containsString("href=\"/staff/bookings\"")));
        mvc.perform(get("/").with(as(alice))).andExpect(content().string(containsString("My bookings")));
        mvc.perform(get("/").with(as(Role.RECEPTIONIST))).andExpect(content().string(not(containsString("My bookings"))));
    }
}
