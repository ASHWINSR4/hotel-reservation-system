package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** In the dev profile the reset link is written to the log instead of being emailed. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@ExtendWith(OutputCaptureExtension.class)
class DevResetLinkLoggingTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void resetLinkIsLoggedInsteadOfEmailed(CapturedOutput output) throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("email", "customer@example.com"));

        assertThat(output.getAll())
                .contains("DEV ONLY: password reset link for customer@example.com")
                .contains("http://localhost:8080/reset-password?token=");
    }

    @Test
    void nothingIsLoggedForAnUnknownEmail(CapturedOutput output) throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("email", "nobody-at-all@example.com"));

        assertThat(output.getAll()).doesNotContain("nobody-at-all@example.com");
    }
}
