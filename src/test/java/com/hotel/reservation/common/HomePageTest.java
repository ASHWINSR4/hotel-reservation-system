package com.hotel.reservation.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.security.AppUserDetails;

/**
 * The public home page and the files it needs. A visitor who is not signed in can open the home page and the
 * stylesheet, script and photos; nothing else about security changes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HomePageTest {

    private static final Pattern IMG = Pattern.compile("<img\\b[^>]*>");

    @Autowired
    private MockMvc mvc;

    @Test
    void theHomePageIsPublicAndShowsTheHeadlineAndTheNavigation() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Book Your Comfort Room Today.")))
                .andExpect(content().string(containsString("Comfort")))
                .andExpect(content().string(containsString("Calm")))
                .andExpect(content().string(containsString("Care")))
                .andExpect(content().string(containsString("class=\"nav-link\" data-nav=\"home\"")))
                .andExpect(content().string(containsString("href=\"/bookings/search\"")))
                .andExpect(content().string(containsString("href=\"/#facilities\"")))
                .andExpect(content().string(containsString("href=\"/#wedding\"")))
                .andExpect(content().string(containsString("href=\"/#around-us\"")))
                .andExpect(content().string(containsString("Book now")))
                .andExpect(content().string(containsString("href=\"/login\"")));
    }

    @Test
    void theThreeAnchorSectionsExistOnTheHomePage() throws Exception {
        String page = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();

        assertThat(page).contains("id=\"facilities\"", "id=\"wedding\"", "id=\"around-us\"");
    }

    @Test
    void everyPhotoHasAnAltTextAndPhotosBelowTheFoldLoadLazily() throws Exception {
        String page = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();

        List<String> images = IMG.matcher(page).results().map(java.util.regex.MatchResult::group).toList();
        assertThat(images).hasSize(5);
        for (String img : images) {
            assertThat(img).as(img).containsPattern("alt=\"[^\"]{10,}\"");
        }
        assertThat(images.stream().filter(i -> i.contains("loading=\"lazy\""))).hasSize(3);
    }

    @Test
    void theStylesheetScriptAndPhotosAreServedToVisitors() throws Exception {
        for (String path : List.of("/css/app.css", "/js/site.js", "/images/hero.jpg", "/images/room.jpg",
                "/images/facilities.jpg", "/images/events.jpg", "/images/building.jpg")) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    void theNavigationHasNoLinkToThePagesOfAnotherRole() throws Exception {
        UserProfile alice = new UserProfile("Alice Guest", "alice@test.example", null, "x-hash", Role.CUSTOMER);
        String customer = mvc.perform(get("/").with(user(new AppUserDetails(alice))))
                .andReturn().getResponse().getContentAsString();
        String visitor = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();

        assertThat(customer).contains("data-nav=\"bookings\"").doesNotContain("data-nav=\"signin\"")
                .doesNotContain("data-nav=\"staff\"").doesNotContain("data-nav=\"admin\"");
        assertThat(visitor).contains("data-nav=\"signin\"").doesNotContain("data-nav=\"bookings\"")
                .doesNotContain("data-nav=\"staff\"").doesNotContain("data-nav=\"admin\"");
    }

    @Test
    void theHeaderFloatsOverThePhotoOnlyOnTheHomePage() throws Exception {
        assertThat(mvc.perform(get("/")).andReturn().getResponse().getContentAsString())
                .contains("<body class=\"page-home nav-home\">");
        assertThat(mvc.perform(get("/login")).andReturn().getResponse().getContentAsString())
                .contains("<body class=\"nav-signin\">").doesNotContain("page-home");
    }
}
