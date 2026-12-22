package com.hotel.reservation.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.booking.model.Booking;
import com.hotel.reservation.booking.model.BookingStatus;
import com.hotel.reservation.booking.service.BookingService;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.payment.model.Payment;
import com.hotel.reservation.payment.model.PaymentEntryType;
import com.hotel.reservation.payment.model.PaymentMethod;
import com.hotel.reservation.payment.model.PaymentStatus;
import com.hotel.reservation.payment.processor.CardPaymentProcessor;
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
 * Pay-at-hotel tests. Set up like the booking tests: the clock is fixed at 10 June 2030, each test starts
 * signed in as a customer with one pending booking, and every test is rolled back.
 */
@SpringBootTest
@Transactional
class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2030-06-10T04:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2030, 6, 10);

    @Autowired
    private PaymentService paymentService;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private BookingService bookings;
    @Autowired
    private AuditService audit;
    @Autowired
    private UserRepository users;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;
    @MockBean
    private Clock clock;

    private Booking booking;

    @BeforeEach
    void signInAndBookARoom() {
        when(clock.instant()).thenReturn(NOW);
        UserProfile alice = users.save(
                new UserProfile("Test alice", "alice@test.example", null, "not-a-real-hash", Role.CUSTOMER));
        AppUserDetails principal = new AppUserDetails(alice);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));

        RoomType type = types.saveAndFlush(new RoomType("Standard", null, new BigDecimal("100.00"), 2, null));
        rooms.saveAndFlush(new Room("S-1", 1, type));
        booking = bookings.create(type.getId(), TODAY.plusDays(5), TODAY.plusDays(7), 2);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void payingAtTheHotelRecordsAPendingPaymentAndConfirmsTheBooking() {
        Payment payment = paymentService.payAtHotel(booking.getId(), "key-1");

        assertThat(payment.getEntryType()).isEqualTo(PaymentEntryType.PAYMENT);
        assertThat(payment.getMethod()).isEqualTo(PaymentMethod.PAY_AT_HOTEL);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_AT_HOTEL);
        assertThat(payment.getAmount()).isEqualByComparingTo(booking.getTotalAmount());
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void theSameKeyTwiceReturnsTheSamePaymentAndNoSecondRow() {
        Payment first = paymentService.payAtHotel(booking.getId(), "key-1");
        Payment second = paymentService.payAtHotel(booking.getId(), "key-1");

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(payments.findByBookingIdOrderByIdAsc(booking.getId())).hasSize(1);
    }

    @Test
    void anUnknownBookingIsNotFound() {
        assertThatThrownBy(() -> paymentService.payAtHotel(999_999L, "key-1"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aBookingThatIsNotPendingCannotBePaidForAndLeavesNoPayment() {
        bookings.cancel(booking.getId());

        assertThatThrownBy(() -> paymentService.payAtHotel(booking.getId(), "key-1"))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(payments.findByBookingIdOrderByIdAsc(booking.getId())).isEmpty();
    }

    @Test
    void payingAtTheHotelWritesAnAuditEntry() {
        Payment payment = paymentService.payAtHotel(booking.getId(), "key-1");

        List<AuditLog> entries = auditFor("Payment", payment.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getAction()).isEqualTo(AuditAction.PAYMENT_PENDING_AT_HOTEL);
    }

    @Test
    void aCardPaymentWithANormalTokenSucceedsAndConfirmsTheBooking() {
        Payment payment = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1", "tok_visa");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void aDeclinedCardPaymentIsSavedAsFailedAndTheBookingStaysPending() {
        Payment payment = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1",
                CardPaymentProcessor.DECLINE_TOKEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getReason()).isNotBlank();
        assertThat(payments.findByBookingIdOrderByIdAsc(booking.getId())).hasSize(1);
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void aPayPalPaymentWithANormalTokenSucceedsAndConfirmsTheBooking() {
        Payment payment = paymentService.pay(booking.getId(), PaymentMethod.PAYPAL, "key-1", "tok_paypal");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(bookings.getMine(booking.getId()).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void payingTwiceWithTheSameKeyReturnsTheSamePaymentAndNoSecondRow() {
        Payment first = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1", "tok_visa");
        Payment second = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1", "tok_visa");

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(payments.findByBookingIdOrderByIdAsc(booking.getId())).hasSize(1);
    }

    @Test
    void aSuccessfulCardPaymentWritesAPaymentSucceededAuditEntry() {
        Payment payment = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1", "tok_visa");

        List<AuditLog> entries = auditFor("Payment", payment.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getAction()).isEqualTo(AuditAction.PAYMENT_SUCCEEDED);
    }

    @Test
    void aDeclinedCardPaymentWritesAPaymentFailedAuditEntry() {
        Payment payment = paymentService.pay(booking.getId(), PaymentMethod.CARD, "key-1",
                CardPaymentProcessor.DECLINE_TOKEN);

        List<AuditLog> entries = auditFor("Payment", payment.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getAction()).isEqualTo(AuditAction.PAYMENT_FAILED);
    }

    /** Audit entries about one record, newest first. Reading the log is for admins, so this switches briefly. */
    private List<AuditLog> auditFor(String entityType, Long entityId) {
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
