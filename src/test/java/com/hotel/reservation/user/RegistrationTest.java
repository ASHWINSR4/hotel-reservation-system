package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistrationTest {

    private static final String GOOD_PASSWORD = "Sunrise-Garden-7";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;

    private long usersBefore;

    @BeforeEach
    void countUsers() {
        usersBefore = users.count();
    }

    /** A valid registration. Pass name, value pairs to replace fields (MockMvc's param() would add a second value). */
    private MockHttpServletRequestBuilder registration(String... overrides) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("name", "Nimali Perera");
        fields.put("email", "nimali@test.example");
        fields.put("phone", "+94 77 123 4567");
        fields.put("password", GOOD_PASSWORD);
        fields.put("confirmPassword", GOOD_PASSWORD);
        for (int i = 0; i < overrides.length; i += 2) {
            fields.put(overrides[i], overrides[i + 1]);
        }
        MockHttpServletRequestBuilder request = post("/register").with(csrf());
        fields.forEach(request::param);
        return request;
    }

    @Test
    void registerPageShowsAllFields() throws Exception {
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(content().string(containsString("Full name")))
                .andExpect(content().string(containsString("Confirm password")));
    }

    @Test
    void validRegistrationCreatesActiveCustomer() throws Exception {
        mvc.perform(registration()).andExpect(redirectedUrl("/login?registered"));

        UserProfile user = users.findByEmail("nimali@test.example").orElseThrow();
        assertThat(user.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getName()).isEqualTo("Nimali Perera");
        assertThat(user.getPhone()).isEqualTo("+94 77 123 4567");
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain(GOOD_PASSWORD);
        assertThat(encoder.matches(GOOD_PASSWORD, user.getPasswordHash())).isTrue();
        assertThat(users.count()).isEqualTo(usersBefore + 1);
    }

    @Test
    void newCustomerCanSignInRightAway() throws Exception {
        mvc.perform(registration());
        mvc.perform(formLogin().userParameter("email").user("nimali@test.example").password(GOOD_PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void roleCannotBeChosenByTheRequest() throws Exception {
        mvc.perform(registration("role", "ADMIN", "active", "false"))
                .andExpect(redirectedUrl("/login?registered"));

        UserProfile user = users.findByEmail("nimali@test.example").orElseThrow();
        assertThat(user.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void emailIsStoredLowerCase() throws Exception {
        mvc.perform(registration("email", "  Nimali@Test.Example "))
                .andExpect(redirectedUrl("/login?registered"));
        assertThat(users.findByEmail("nimali@test.example")).isPresent();
    }

    @Test
    void duplicateEmailIsRejectedWithInlineError() throws Exception {
        users.save(new UserProfile("Existing", "nimali@test.example", null, encoder.encode(GOOD_PASSWORD), Role.CUSTOMER));
        long before = users.count();

        mvc.perform(registration("email", "NIMALI@test.example"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrorCode("form", "email", "taken"))
                .andExpect(content().string(containsString("That email is already registered")));

        assertThat(users.count()).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(strings = { "Short1A", "alllowercase1", "ALLUPPERCASE1", "NoDigitsHere" })
    void weakPasswordsAreRejected(String weak) throws Exception {
        mvc.perform(registration("password", weak, "confirmPassword", weak))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("form", "password"))
                .andExpect(content().string(containsString("8 to 72 characters")));
        assertThat(users.count()).isEqualTo(usersBefore);
    }

    @Test
    void tooLongPasswordIsRejectedBecauseBcryptWouldCutIt() throws Exception {
        String longPassword = "Aa1" + "x".repeat(70);
        mvc.perform(registration("password", longPassword, "confirmPassword", longPassword))
                .andExpect(model().attributeHasFieldErrors("form", "password"));
    }

    @Test
    void mismatchedConfirmationIsRejected() throws Exception {
        mvc.perform(registration("confirmPassword", "Different-Pass-1"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("form", "confirmPassword", "mismatch"))
                .andExpect(content().string(containsString("The passwords do not match")));
        assertThat(users.count()).isEqualTo(usersBefore);
    }

    @Test
    void emptyFormShowsAnErrorOnEveryField() throws Exception {
        mvc.perform(post("/register").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "name", "email", "phone", "password",
                        "confirmPassword"))
                .andExpect(content().string(containsString("Please check the highlighted fields")));
    }

    @ParameterizedTest
    @ValueSource(strings = { "not-an-email", "a@b", "two@@test.example", "space in@test.example" })
    void badEmailsAreRejected(String email) throws Exception {
        mvc.perform(registration("email", email))
                .andExpect(model().attributeHasFieldErrors("form", "email"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "12345", "+94 77 <script>", "1111111111111111111111111" })
    void badPhonesAreRejected(String phone) throws Exception {
        mvc.perform(registration("phone", phone))
                .andExpect(model().attributeHasFieldErrors("form", "phone"));
    }

    @Test
    void passwordIsNeverEchoedBackIntoThePage() throws Exception {
        mvc.perform(registration("email", "bad", "password", "Echo-Check-123", "confirmPassword", "Echo-Check-123"))
                .andExpect(content().string(not(containsString("Echo-Check-123"))));
    }

    @Test
    void registrationNeedsACsrfToken() throws Exception {
        mvc.perform(post("/register")
                        .param("name", "X").param("email", "x@test.example").param("phone", "+94 77 123 4567")
                        .param("password", GOOD_PASSWORD).param("confirmPassword", GOOD_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expired"));
        assertThat(users.count()).isEqualTo(usersBefore);
    }

    @Test
    void loginPageLinksToRegisterAndForgotPassword() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(content().string(containsString("href=\"/register\"")))
                .andExpect(content().string(containsString("href=\"/forgot-password\"")));
    }

    @Test
    void headerShowsRegisterLinkToVisitors() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/register\"")));
    }

    @Test
    void signedInUserIsSentAwayFromRegisterPage() throws Exception {
        users.save(new UserProfile("Rita", "rita@test.example", null, encoder.encode(GOOD_PASSWORD), Role.RECEPTIONIST));
        var session = mvc.perform(formLogin().userParameter("email").user("rita@test.example").password(GOOD_PASSWORD))
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/register").session((org.springframework.mock.web.MockHttpSession) session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff"));
    }

    @Test
    void loginPageShowsAccountCreatedMessage() throws Exception {
        mvc.perform(get("/login").param("registered", ""))
                .andExpect(content().string(containsString("Your account is ready")));
    }
}
