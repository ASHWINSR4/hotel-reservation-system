package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.notification.PasswordResetNotifier;
import com.hotel.reservation.user.model.PasswordResetToken;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.PasswordResetTokenRepository;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.service.PasswordResetService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetTest {

    private static final String OLD_PASSWORD = "Old-Password-1";
    private static final String NEW_PASSWORD = "Brand-New-Pass-2";
    private static final String EMAIL = "cathy@test.example";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordResetTokenRepository tokens;
    @Autowired
    private PasswordEncoder encoder;
    @MockBean
    private PasswordResetNotifier notifier;

    @BeforeEach
    void createUser() {
        users.save(new UserProfile("Cathy Customer", EMAIL, null, encoder.encode(OLD_PASSWORD), Role.CUSTOMER));
    }

    // ---- forgot password ----

    @Test
    void forgotPasswordPageHasEmailField() throws Exception {
        mvc.perform(get("/forgot-password"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Send reset link")));
    }

    @Test
    void knownAndUnknownEmailsGetExactlyTheSameAnswer() throws Exception {
        ResultActions known = forgot(EMAIL);
        ResultActions unknown = forgot("nobody@test.example");

        known.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/forgot-password?sent"));
        unknown.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/forgot-password?sent"));

        String body = mvc.perform(get("/forgot-password").param("sent", "")).andReturn().getResponse()
                .getContentAsString();
        assertThat(body).contains("If an account exists for that email");
    }

    @Test
    void messageDoesNotMentionWhetherTheAccountExists() throws Exception {
        mvc.perform(get("/forgot-password").param("sent", ""))
                .andExpect(content().string(containsString("If an account exists for that email")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("not found"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("No account"))));
    }

    @Test
    void linkIsSentOnlyForAnActiveAccount() throws Exception {
        UserProfile gone = users.save(new UserProfile("Gone", "gone@test.example", null, encoder.encode(OLD_PASSWORD),
                Role.CUSTOMER));
        gone.deactivate();
        users.saveAndFlush(gone);

        forgot(EMAIL);
        forgot("nobody@test.example");
        forgot("gone@test.example");

        verify(notifier, times(1)).sendResetLink(eq(EMAIL), anyString());
        verify(notifier, never()).sendResetLink(eq("nobody@test.example"), anyString());
        verify(notifier, never()).sendResetLink(eq("gone@test.example"), anyString());
        assertThat(tokens.count()).isEqualTo(1);
    }

    @Test
    void emailLookupIgnoresLetterCase() throws Exception {
        forgot("  CATHY@Test.Example ");
        verify(notifier).sendResetLink(eq(EMAIL), anyString());
    }

    @Test
    void malformedEmailShowsInlineErrorAndSendsNothing() throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("email", "not-an-email"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "email"));
        mvc.perform(post("/forgot-password").with(csrf()).param("email", ""))
                .andExpect(model().attributeHasFieldErrors("form", "email"));
        verify(notifier, never()).sendResetLink(anyString(), anyString());
    }

    @Test
    void failureToDeliverDoesNotChangeTheAnswer() throws Exception {
        doThrow(new IllegalStateException("mail server down")).when(notifier).sendResetLink(anyString(), anyString());
        forgot(EMAIL).andExpect(redirectedUrl("/forgot-password?sent"));
    }

    @Test
    void forgotPasswordNeedsACsrfToken() throws Exception {
        // Refused and sent to the login page; no link is created.
        mvc.perform(post("/forgot-password").param("email", EMAIL))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expired"));
        verify(notifier, never()).sendResetLink(anyString(), anyString());
    }

    // ---- the token ----

    @Test
    void tokenIsStoredOnlyAsAHashAndExpires() throws Exception {
        Instant before = Instant.now();
        String token = requestAndCaptureToken(EMAIL);

        PasswordResetToken stored = tokens.findAll().get(0);
        assertThat(stored.getTokenHash()).isEqualTo(PasswordResetService.hash(token)).isNotEqualTo(token);
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);
        assertThat(stored.getExpiresAt())
                .isAfter(before.plus(29, ChronoUnit.MINUTES))
                .isBefore(Instant.now().plus(31, ChronoUnit.MINUTES));
    }

    @Test
    void everyRequestMakesADifferentToken() throws Exception {
        String first = requestAndCaptureToken(EMAIL);
        String second = requestAndCaptureToken(EMAIL);
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void aNewRequestReplacesTheEarlierLink() throws Exception {
        String first = requestAndCaptureToken(EMAIL);
        String second = requestAndCaptureToken(EMAIL);

        assertThat(tokens.count()).isEqualTo(1);
        mvc.perform(get("/reset-password").param("token", first)).andExpect(model().attribute("invalid", true));
        mvc.perform(get("/reset-password").param("token", second)).andExpect(model().attribute("invalid", false));
    }

    // ---- the reset page ----

    @Test
    void validTokenShowsTheResetForm() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a new password")))
                .andExpect(content().string(containsString("Confirm new password")))
                .andExpect(content().string(containsString(token)));
    }

    @Test
    void resetPageKeepsTheTokenOutOfRefererHeaders() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void resettingChangesThePasswordAndAllowsSignIn() throws Exception {
        String token = requestAndCaptureToken(EMAIL);

        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));

        UserProfile user = users.findByEmail(EMAIL).orElseThrow();
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain(NEW_PASSWORD);
        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(NEW_PASSWORD))
                .andExpect(authenticated());
        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(OLD_PASSWORD))
                .andExpect(unauthenticated());
    }

    @Test
    void aLinkWorksOnlyOnce() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));

        reset(token, "Another-Pass-3", "Another-Pass-3")
                .andExpect(status().isOk())
                .andExpect(model().attribute("invalid", true))
                .andExpect(content().string(containsString("Link not valid")));
        mvc.perform(formLogin().userParameter("email").user(EMAIL).password("Another-Pass-3"))
                .andExpect(unauthenticated());
        assertThat(tokens.count()).isZero();
    }

    @Test
    void expiredLinkIsRejected() throws Exception {
        UserProfile user = users.findByEmail(EMAIL).orElseThrow();
        String token = "expired-token-value-for-the-test-0123456789";
        tokens.saveAndFlush(new PasswordResetToken(user, PasswordResetService.hash(token),
                Instant.now().minusSeconds(1)));

        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(model().attribute("invalid", true))
                .andExpect(content().string(containsString("expired or has already been used")));
        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(model().attribute("invalid", true));

        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(OLD_PASSWORD)).andExpect(authenticated());
    }

    @Test
    void unknownOrMissingTokenIsRejected() throws Exception {
        mvc.perform(get("/reset-password").param("token", "nonsense")).andExpect(model().attribute("invalid", true));
        mvc.perform(get("/reset-password")).andExpect(model().attribute("invalid", true));
        reset("nonsense", NEW_PASSWORD, NEW_PASSWORD).andExpect(model().attribute("invalid", true));
        reset("", NEW_PASSWORD, NEW_PASSWORD).andExpect(model().attribute("invalid", true));
    }

    @Test
    void weakNewPasswordIsRejectedAndTheLinkStaysUsable() throws Exception {
        String token = requestAndCaptureToken(EMAIL);

        reset(token, "weak", "weak")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "password"))
                .andExpect(content().string(containsString("8 to 72 characters")));

        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(OLD_PASSWORD)).andExpect(authenticated());
        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));
    }

    @Test
    void mismatchedConfirmationIsRejected() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        reset(token, NEW_PASSWORD, "Something-Else-9")
                .andExpect(model().attributeHasFieldErrorCode("form", "confirmPassword", "mismatch"));
        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(OLD_PASSWORD)).andExpect(authenticated());
    }

    @Test
    void deactivatingTheAccountKillsItsLinks() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        UserProfile user = users.findByEmail(EMAIL).orElseThrow();
        user.deactivate();
        users.saveAndFlush(user);

        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(model().attribute("invalid", true));
    }

    @Test
    void resetNeedsACsrfToken() throws Exception {
        String token = requestAndCaptureToken(EMAIL);
        mvc.perform(post("/reset-password").param("token", token).param("password", NEW_PASSWORD)
                .param("confirmPassword", NEW_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().userParameter("email").user(EMAIL).password(OLD_PASSWORD)).andExpect(authenticated());
    }

    @Test
    void loginPageShowsPasswordChangedMessage() throws Exception {
        mvc.perform(get("/login").param("reset", ""))
                .andExpect(content().string(containsString("Your password has been changed")));
    }

    // ---- helpers ----

    private ResultActions forgot(String email) throws Exception {
        return mvc.perform(post("/forgot-password").with(csrf()).param("email", email));
    }

    private ResultActions reset(String token, String password, String confirm) throws Exception {
        return mvc.perform(post("/reset-password").with(csrf()).param("token", token)
                .param("password", password).param("confirmPassword", confirm));
    }

    /** Asks for a reset and returns the secret token from the link the notifier was given. */
    private String requestAndCaptureToken(String email) throws Exception {
        org.mockito.Mockito.clearInvocations(notifier);
        forgot(email).andExpect(redirectedUrl("/forgot-password?sent"));
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(eq(email), link.capture());
        assertThat(link.getValue()).startsWith("http://localhost:8080/reset-password?token=");
        return link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());
    }
}
