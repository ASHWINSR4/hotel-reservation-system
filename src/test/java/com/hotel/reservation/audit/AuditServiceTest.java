package com.hotel.reservation.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

/** The clock is set far in the future, so entries made here are always the newest ones. */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class AuditServiceTest {

    private static final Instant NOW = Instant.parse("2100-01-01T10:00:00Z");

    @Autowired
    private AuditService audit;
    @MockBean
    private Clock clock;

    @BeforeEach
    void setTime() {
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void recordStoresEveryField() {
        audit.record(AuditAction.CUSTOMER_REGISTERED, 7L, " Nimali@Test.Example ", "UserProfile", 7L,
                "Self-registration");

        AuditLog entry = newest();
        assertThat(entry.getId()).isNotNull();
        assertThat(entry.getTimestamp()).isEqualTo(NOW);
        assertThat(entry.getActorUserId()).isEqualTo(7L);
        assertThat(entry.getActorEmail()).isEqualTo("nimali@test.example");
        assertThat(entry.getAction()).isEqualTo(AuditAction.CUSTOMER_REGISTERED);
        assertThat(entry.getEntityType()).isEqualTo("UserProfile");
        assertThat(entry.getEntityId()).isEqualTo(7L);
        assertThat(entry.getDetails()).isEqualTo("Self-registration");
    }

    @Test
    void everythingButTheActionMayBeEmpty() {
        audit.record(AuditAction.SIGN_IN_FAILED, null, null, null, null, null);

        AuditLog entry = newest();
        assertThat(entry.getActorUserId()).isNull();
        assertThat(entry.getActorEmail()).isNull();
        assertThat(entry.getDetails()).isNull();
    }

    @Test
    void actionIsRequired() {
        assertThatThrownBy(() -> audit.record(null, null, null, null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "My-Secret-Pass-1", "Dev#Password1", "pass@word", "two words@test.example" })
    void textThatIsNotAnEmailIsNotStoredAsOne(String typed) {
        audit.record(AuditAction.SIGN_IN_FAILED, null, typed, null, null, "Sign-in was refused");

        assertThat(newest().getActorEmail()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "password=Hunter2-Secret",
        "Token: abc123def",
        "cvv=987",
        "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy",
        "4111111111111111",
        "4111 1111 1111 1111",
        "5500-0000-0000-0004",
        "q7Zr2nXk9LmP4sTv8WbY1cDf6GhJ3aEu5oRiNxQwKzM",
        "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08"
    })
    void secretsInDetailsAreMasked(String secret) {
        audit.record(AuditAction.SIGN_IN_FAILED, null, null, null, null, "before " + secret + " after");

        assertThat(newest().getDetails()).isEqualTo("before [removed] after");
    }

    @Test
    void ordinaryDetailsAreKept() {
        String details = "Password reset requested for booking BK-20260131, 2 nights, phone +94 77 123 4567";
        audit.record(AuditAction.PASSWORD_RESET_REQUESTED, null, null, null, null, details);

        assertThat(newest().getDetails()).isEqualTo(details);
    }

    @Test
    void longTextIsCutToFitTheColumns() {
        audit.record(AuditAction.SIGN_IN_FAILED, null, null, "T".repeat(80), null, "word ".repeat(100));

        AuditLog entry = newest();
        assertThat(entry.getEntityType()).hasSize(50);
        assertThat(entry.getDetails()).hasSize(255);
    }

    @Test
    void latestReturnsNewestFirstInPages() {
        for (int i = 0; i <= AuditService.PAGE_SIZE; i++) {
            when(clock.instant()).thenReturn(NOW.plusSeconds(i));
            audit.record(AuditAction.SIGN_IN_SUCCEEDED, null, null, null, null, "entry " + i);
        }

        assertThat(audit.latest(0).getContent()).hasSize(AuditService.PAGE_SIZE)
                .extracting(AuditLog::getDetails)
                .startsWith("entry 20", "entry 19")
                .endsWith("entry 1");
        assertThat(audit.latest(1).getContent().get(0).getDetails()).isEqualTo("entry 0");
    }

    @Test
    void entriesFromTheSameInstantAreOrderedByInsertion() {
        audit.record(AuditAction.SIGN_IN_SUCCEEDED, null, null, null, null, "first");
        audit.record(AuditAction.SIGN_IN_SUCCEEDED, null, null, null, null, "second");

        assertThat(audit.latest(0).getContent()).extracting(AuditLog::getDetails).startsWith("second", "first");
    }

    @Test
    void outOfRangePageNumbersAreClamped() {
        assertThat(audit.latest(-5).getNumber()).isZero();
        assertThat(audit.latest(Integer.MAX_VALUE).getContent()).isEmpty();
    }

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void receptionistCannotReadTheLog() {
        assertThatThrownBy(() -> audit.latest(0)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotReadTheLog() {
        assertThatThrownBy(() -> audit.latest(0)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void theLogHasNoWayToChangeOrDeleteEntries() {
        assertThat(AuditLogRepository.class.getMethods()).extracting(Method::getName)
                .containsExactlyInAnyOrder("save", "findAll");
        assertThat(Arrays.stream(AuditLog.class.getDeclaredMethods())
                .filter(m -> !m.isSynthetic() && Modifier.isPublic(m.getModifiers())))
                .allMatch(m -> m.getName().startsWith("get"));
    }

    private AuditLog newest() {
        return audit.latest(0).getContent().get(0);
    }
}
