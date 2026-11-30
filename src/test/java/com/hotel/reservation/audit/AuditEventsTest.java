package com.hotel.reservation.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.notification.PasswordResetNotifier;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.service.PasswordResetService;

/** The real sign-in, register and forgot-password requests each leave the right entry, without secrets. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuditEventsTest {

    private static final String PASSWORD = "Correct-Horse-9";
    private static final String EMAIL = "cathy@test.example";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AuditLogRepository entries;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;
    @MockBean
    private PasswordResetNotifier notifier;
    @MockBean
    private Clock clock;

    private UserProfile cathy;
    private long lastIdBefore;

    @BeforeEach
    void createUser() {
        when(clock.instant()).thenReturn(Instant.parse("2100-01-01T10:00:00Z"));
        cathy = users.save(new UserProfile("Cathy Customer", EMAIL, null, encoder.encode(PASSWORD), Role.CUSTOMER));
        lastIdBefore = all().stream().mapToLong(AuditLog::getId).max().orElse(0);
    }

    @Test
    void successfulSignInIsRecordedOnce() throws Exception {
        signIn(" Cathy@Test.Example ", PASSWORD);

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.SIGN_IN_SUCCEEDED);
        assertThat(entry.getActorUserId()).isEqualTo(cathy.getId());
        assertThat(entry.getActorEmail()).isEqualTo(EMAIL);
        assertThat(entry.getEntityType()).isEqualTo("UserProfile");
        assertThat(entry.getEntityId()).isEqualTo(cathy.getId());
        assertNoSecrets(entry, PASSWORD, cathy.getPasswordHash());
    }

    @Test
    void wrongPasswordIsRecordedAgainstTheAccount() throws Exception {
        signIn(EMAIL, "Wrong-Password-1");

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.SIGN_IN_FAILED);
        assertThat(entry.getActorUserId()).isNull();
        assertThat(entry.getActorEmail()).isEqualTo(EMAIL);
        assertThat(entry.getEntityId()).isEqualTo(cathy.getId());
        assertNoSecrets(entry, "Wrong-Password-1", cathy.getPasswordHash());
    }

    @Test
    void unknownEmailIsRecordedWithoutAnAccount() throws Exception {
        signIn("nobody@test.example", PASSWORD);

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.SIGN_IN_FAILED);
        assertThat(entry.getActorEmail()).isEqualTo("nobody@test.example");
        assertThat(entry.getEntityId()).isNull();
    }

    @Test
    void passwordTypedIntoTheEmailBoxIsNotStored() throws Exception {
        signIn("My-Secret-Pass-1", "x");

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getActorEmail()).isNull();
        assertNoSecrets(entry, "My-Secret-Pass-1", "my-secret-pass-1");
    }

    @Test
    void deactivatedAccountIsRecordedAsSuch() throws Exception {
        cathy.deactivate();
        users.saveAndFlush(cathy);

        signIn(EMAIL, PASSWORD);

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.SIGN_IN_FAILED);
        assertThat(entry.getDetails()).isEqualTo("Account is deactivated");
    }

    @Test
    void registrationIsRecorded() throws Exception {
        register("nimali@test.example").andExpect(redirectedUrl("/login?registered"));

        UserProfile nimali = users.findByEmail("nimali@test.example").orElseThrow();
        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.CUSTOMER_REGISTERED);
        assertThat(entry.getActorUserId()).isEqualTo(nimali.getId());
        assertThat(entry.getActorEmail()).isEqualTo("nimali@test.example");
        assertThat(entry.getEntityId()).isEqualTo(nimali.getId());
        assertNoSecrets(entry, PASSWORD, nimali.getPasswordHash());
    }

    @Test
    void refusedRegistrationIsNotRecorded() throws Exception {
        register(EMAIL);

        assertThat(newEntries()).isEmpty();
    }

    @Test
    void resetRequestIsRecordedWithoutTheToken() throws Exception {
        forgot(EMAIL);

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(eq(EMAIL), link.capture());
        String token = link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.PASSWORD_RESET_REQUESTED);
        assertThat(entry.getActorUserId()).isNull();
        assertThat(entry.getActorEmail()).isEqualTo(EMAIL);
        assertThat(entry.getEntityId()).isEqualTo(cathy.getId());
        assertNoSecrets(entry, token, PasswordResetService.hash(token));
    }

    @Test
    void resetRequestForAnUnknownEmailIsRecordedToo() throws Exception {
        forgot("nobody@test.example");

        AuditLog entry = onlyNewEntry();
        assertThat(entry.getAction()).isEqualTo(AuditAction.PASSWORD_RESET_REQUESTED);
        assertThat(entry.getActorEmail()).isEqualTo("nobody@test.example");
        assertThat(entry.getEntityId()).isNull();
        verify(notifier, never()).sendResetLink(anyString(), anyString());
    }

    private void signIn(String email, String password) throws Exception {
        mvc.perform(formLogin().userParameter("email").user(email).password(password));
    }

    private void forgot(String email) throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("email", email))
                .andExpect(redirectedUrl("/forgot-password?sent"));
    }

    private ResultActions register(String email) throws Exception {
        return mvc.perform(post("/register").with(csrf())
                .param("name", "Nimali Perera").param("email", email).param("phone", "+94 77 123 4567")
                .param("password", PASSWORD).param("confirmPassword", PASSWORD));
    }

    private List<AuditLog> all() {
        return entries.findAll(Pageable.unpaged()).getContent();
    }

    private List<AuditLog> newEntries() {
        return all().stream().filter(e -> e.getId() > lastIdBefore).toList();
    }

    private AuditLog onlyNewEntry() {
        assertThat(newEntries()).hasSize(1);
        return newEntries().get(0);
    }

    private static void assertNoSecrets(AuditLog entry, String... secrets) {
        String stored = entry.getActorEmail() + "|" + entry.getEntityType() + "|" + entry.getDetails();
        assertThat(stored).doesNotContain(secrets);
    }
}
