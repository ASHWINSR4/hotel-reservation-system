package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.hotel.reservation.user.repository.UserRepository;

/**
 * The local profile creates the staff accounts at startup. Only the packaged application.properties
 * is read and the database is H2, so a developer's application-local.properties and MySQL are
 * never touched.
 */
@SpringBootTest(args = {
        "--spring.config.location=classpath:/application.properties",
        "--spring.datasource.url=jdbc:h2:mem:local-bootstrap-test;DB_CLOSE_DELAY=-1",
        "--spring.datasource.driver-class-name=org.h2.Driver",
        "--app.bootstrap.admin.email=boss@test.example",
        "--app.bootstrap.admin.password=Admin-Secret-1",
        "--app.bootstrap.receptionist.email=desk@test.example",
        "--app.bootstrap.receptionist.password=Desk-Secret-2"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalProfileBootstrapTest {

    @Autowired
    private Environment environment;
    @Autowired
    private UserRepository users;
    @Autowired
    private MockMvc mvc;

    @Test
    void usesTheTestDatabase() {
        assertThat(environment.getProperty("spring.datasource.url")).startsWith("jdbc:h2:mem:");
    }

    @Test
    void createsOnlyTheTwoStaffAccounts() {
        assertThat(users.count()).isEqualTo(2);
    }

    @Test
    void staffCanSignInAndLandByRole() throws Exception {
        signInExpecting("boss@test.example", "Admin-Secret-1", "/admin");
        signInExpecting("desk@test.example", "Desk-Secret-2", "/staff");
    }

    private void signInExpecting(String email, String password, String landing) throws Exception {
        mvc.perform(formLogin().userParameter("email").user(email).password(password))
                .andExpect(authenticated())
                .andExpect(redirectedUrl(landing));
    }
}
