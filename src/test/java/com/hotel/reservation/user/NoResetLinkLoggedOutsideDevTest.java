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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

/** Outside dev (the default profile) the link must never reach the log, because a link in a log is a working reset. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@Transactional
class NoResetLinkLoggedOutsideDevTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;

    @Test
    void linkIsNeverWrittenToTheLog(CapturedOutput output) throws Exception {
        users.save(new UserProfile("Log Check", "logcheck@test.example", null, encoder.encode("Passw0rd-Log-1"),
                Role.CUSTOMER));

        mvc.perform(post("/forgot-password").with(csrf()).param("email", "logcheck@test.example"));

        assertThat(output.getAll())
                .contains("no email sender is configured")
                .doesNotContain("/reset-password?token=")
                .doesNotContain("logcheck@test.example");
    }
}
