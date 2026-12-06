package com.hotel.reservation.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.hotel.reservation.common.config.HotelProperties;

@SpringBootTest
@AutoConfigureMockMvc
class HotelDetailsTest {

    @Autowired
    private HotelProperties hotel;
    @Autowired
    private MockMvc mvc;

    @Test
    void detailsComeFromConfiguration() {
        assertThat(hotel.getName()).isEqualTo("GR PLAZA");
        assertThat(hotel.getPhone()).isEqualTo("+94 76 651 4423");
        assertThat(hotel.getEmail()).isEqualTo("grplaza@gmail.com");
        assertThat(hotel.getPhoneLink()).isEqualTo("+94766514423");
    }

    @Test
    void headerAndFooterBothShowThem() throws Exception {
        String page = mvc.perform(get("/login")).andReturn().getResponse().getContentAsString();

        assertThat(page).contains("GR PLAZA", "+94 76 651 4423", "grplaza@gmail.com",
                "href=\"tel:+94766514423\"", "href=\"mailto:grplaza@gmail.com\"");
        // once in the header strip and once in the footer
        assertThat(count(page, "grplaza@gmail.com\">")).isEqualTo(2);
        assertThat(count(page, "+94 76 651 4423</a>")).isEqualTo(2);
        assertThat(page).contains("class=\"topbar\"");
    }

    @Test
    void everyPageUsesTheSameDetails() throws Exception {
        for (String path : List.of("/", "/login", "/register", "/forgot-password", "/reset-password")) {
            String page = mvc.perform(get(path)).andReturn().getResponse().getContentAsString();
            assertThat(page).as(path).contains("GR PLAZA").contains("grplaza@gmail.com");
        }
    }

    @Test
    void templatesNeverRepeatTheValues() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/templates"))) {
            List<Path> html = files.filter(p -> p.toString().endsWith(".html")).toList();
            assertThat(html).isNotEmpty();
            for (Path file : html) {
                String text = Files.readString(file);
                assertThat(text).as(file.toString())
                        .doesNotContain("GR PLAZA")
                        .doesNotContain("+94")
                        .doesNotContain("grplaza");
            }
        }
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }
}
