package com.hotel.reservation.audit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.security.AppUserDetails;

/** Who can open /admin/audit and what it shows. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuditLogPageTest {

    private static final Instant NOW = Instant.parse("2100-01-01T10:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AuditService audit;
    @MockBean
    private Clock clock;

    @BeforeEach
    void setTime() {
        when(clock.instant()).thenReturn(NOW);
    }

    private static RequestPostProcessor as(Role role) {
        return user(new AppUserDetails(new UserProfile("Test User", "someone@test.example", null, "unused", role)));
    }

    @Test
    void adminCanOpenTheLog() throws Exception {
        mvc.perform(get("/admin/audit").with(as(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Audit log")))
                .andExpect(content().string(containsString("GR PLAZA")));
    }

    /** Receptionists and customers, and housekeeping too. */
    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
    void everyOtherRoleIsForbidden(Role role) throws Exception {
        mvc.perform(get("/admin/audit").with(as(role))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/audit").param("page", "1").with(as(role))).andExpect(status().isForbidden());
    }

    @Test
    void visitorsAreSentToSignIn() throws Exception {
        mvc.perform(get("/admin/audit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void thePageIsReadOnlyEvenForAdmins() throws Exception {
        mvc.perform(post("/admin/audit").with(as(Role.ADMIN)).with(csrf()))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(delete("/admin/audit").with(as(Role.ADMIN)).with(csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void entriesAreShownNewestFirstInHotelTime() throws Exception {
        audit.record(AuditAction.SIGN_IN_FAILED, null, "older@test.example", null, null, "older entry");
        when(clock.instant()).thenReturn(NOW.plusSeconds(60));
        audit.record(AuditAction.SIGN_IN_SUCCEEDED, 5L, "newer@test.example", "UserProfile", 5L, "newer entry");

        mvc.perform(get("/admin/audit").with(as(Role.ADMIN)))
                .andExpect(content().string(stringContainsInOrder(List.of("newer entry", "older entry"))))
                // 10:01 UTC is 15:31 in Asia/Colombo
                .andExpect(content().string(containsString("1 Jan 2100, 15:31:00")))
                .andExpect(content().string(containsString("UserProfile #5")));
    }

    @Test
    void entriesAreSplitIntoPages() throws Exception {
        for (int i = 0; i <= AuditService.PAGE_SIZE; i++) {
            when(clock.instant()).thenReturn(NOW.plusSeconds(i));
            audit.record(AuditAction.SIGN_IN_SUCCEEDED, null, null, null, null, "entry-" + i + ".");
        }

        mvc.perform(get("/admin/audit").with(as(Role.ADMIN)))
                .andExpect(content().string(containsString("entry-20.")))
                .andExpect(content().string(not(containsString("entry-0."))))
                .andExpect(content().string(containsString("href=\"/admin/audit?page=1\"")));
        mvc.perform(get("/admin/audit").param("page", "1").with(as(Role.ADMIN)))
                .andExpect(content().string(containsString("entry-0.")))
                .andExpect(content().string(not(containsString("entry-20."))))
                .andExpect(content().string(containsString("href=\"/admin/audit?page=0\"")));
    }

    @Test
    void oddPageNumbersDoNotBreakThePage() throws Exception {
        mvc.perform(get("/admin/audit").param("page", "-3").with(as(Role.ADMIN))).andExpect(status().isOk());
        mvc.perform(get("/admin/audit").param("page", "2147483647").with(as(Role.ADMIN))).andExpect(status().isOk());
        mvc.perform(get("/admin/audit").param("page", "abc").with(as(Role.ADMIN))).andExpect(status().isBadRequest());
    }

    @Test
    void storedTextIsEscaped() throws Exception {
        audit.record(AuditAction.SIGN_IN_FAILED, null, "<b>x</b>@test.example", null, null, "<script>x</script>");

        mvc.perform(get("/admin/audit").with(as(Role.ADMIN)))
                .andExpect(content().string(not(containsString("<script>x</script>"))))
                .andExpect(content().string(not(containsString("<b>x</b>"))))
                .andExpect(content().string(containsString("&lt;script&gt;")));
    }

    @Test
    void adminPageLinksToTheLog() throws Exception {
        mvc.perform(get("/admin").with(as(Role.ADMIN)))
                .andExpect(content().string(containsString("href=\"/admin/audit\"")));
    }
}
