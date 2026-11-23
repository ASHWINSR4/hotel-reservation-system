package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.hotel.reservation.user.repository.UserRepository;

/** The dev profile seeds one user per role. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class DevSeedUsersTest {

    private static final String DEV_PASSWORD = "Dev#Password1";

    @Autowired
    private UserRepository users;
    @Autowired
    private MockMvc mvc;

    @Test
    void oneUserPerRoleIsSeeded() {
        assertThat(users.count()).isEqualTo(4);
    }

    @Test
    void seededUsersSignInAndLandByRole() throws Exception {
        signInExpecting("customer@example.com", "/");
        signInExpecting("receptionist@example.com", "/staff");
        signInExpecting("housekeeping@example.com", "/");
        signInExpecting("admin@example.com", "/admin");
    }

    private void signInExpecting(String email, String landing) throws Exception {
        mvc.perform(formLogin().userParameter("email").user(email).password(DEV_PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl(landing));
    }
}
