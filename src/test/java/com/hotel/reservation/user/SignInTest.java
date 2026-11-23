package com.hotel.reservation.user;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

/** Sign in runs in the default profile, so none of the dev seed users are involved. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SignInTest {

    private static final String PASSWORD = "Correct-Horse-9";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;

    @BeforeEach
    void createUsers() {
        save("Cathy Customer", "cathy@test.example", Role.CUSTOMER);
        save("Rita Receptionist", "rita@test.example", Role.RECEPTIONIST);
        save("Adam Admin", "adam@test.example", Role.ADMIN);
    }

    private UserProfile save(String name, String email, Role role) {
        return users.save(new UserProfile(name, email, null, encoder.encode(PASSWORD), role));
    }

    @Test
    void customerSignsInAndLandsOnHome() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("cathy@test.example").password(PASSWORD))
                .andExpect(authenticated().withUsername("cathy@test.example"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void receptionistLandsOnStaffPage() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("rita@test.example").password(PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/staff"));
    }

    @Test
    void adminLandsOnAdminPage() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("adam@test.example").password(PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void emailIsNotCaseSensitive() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("  Cathy@Test.Example ").password(PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("cathy@test.example").password("not-the-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unknownEmailIsRejectedTheSameWay() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("nobody@test.example").password(PASSWORD))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void deactivatedUserCannotSignIn() throws Exception {
        UserProfile cathy = users.findByEmail("cathy@test.example").orElseThrow();
        cathy.deactivate();
        users.saveAndFlush(cathy);

        mvc.perform(formLogin().userParameter("email").user("cathy@test.example").password(PASSWORD))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void passwordIsStoredAsBcryptHash() {
        UserProfile cathy = users.findByEmail("cathy@test.example").orElseThrow();
        org.assertj.core.api.Assertions.assertThat(cathy.getPasswordHash())
                .startsWith("$2")
                .doesNotContain(PASSWORD);
    }

    @Test
    void loginPageShowsInlineErrorAndHotelName() throws Exception {
        mvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("We couldn't sign you in")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hotel Name")));
    }

    @Test
    void staffPageNeedsLogin() throws Exception {
        mvc.perform(get("/staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void customerCannotOpenStaffOrAdminPages() throws Exception {
        MockHttpSession session = signIn("cathy@test.example");
        mvc.perform(get("/staff").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/admin").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void receptionistCanOpenStaffButNotAdmin() throws Exception {
        MockHttpSession session = signIn("rita@test.example");
        mvc.perform(get("/staff").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void adminCanOpenAdminPage() throws Exception {
        MockHttpSession session = signIn("adam@test.example");
        mvc.perform(get("/admin").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Adam Admin")));
    }

    @Test
    void signedInUserIsSentAwayFromLoginPage() throws Exception {
        MockHttpSession session = signIn("rita@test.example");
        mvc.perform(get("/login").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff"));
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        MockHttpSession session = signIn("cathy@test.example");
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void homePageAndStaticStylesAreOpen() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/css/app.css")).andExpect(status().isOk());
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mvc
                .perform(formLogin().userParameter("email").user(email).password(PASSWORD))
                .andReturn().getRequest().getSession(false);
    }
}
