package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.security.AppUserDetails;

/** The admin forms and lists, with the friendly messages. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomScreensTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;

    private final RequestPostProcessor admin = user(
            new AppUserDetails(new UserProfile("Adam Admin", "adam@test.example", null, "unused", Role.ADMIN)));

    private RoomType saveType(String name) {
        return types.saveAndFlush(new RoomType(name, null, new BigDecimal("80.00"), 2, "Wi-Fi"));
    }

    private ResultActions postType(String url, String name, String rate, String guests) throws Exception {
        return mvc.perform(post(url).with(admin).with(csrf()).param("name", name).param("nightlyRate", rate)
                .param("maxGuests", guests).param("description", "").param("amenities", ""));
    }

    private ResultActions postRoom(String url, String number, String floor, String typeId) throws Exception {
        return mvc.perform(post(url).with(admin).with(csrf()).param("roomNumber", number).param("floor", floor)
                .param("roomTypeId", typeId));
    }

    // ---- room types ----

    @Test
    void creatingARoomTypeShowsItInTheList() throws Exception {
        postType("/admin/room-types", "Deluxe", "120.5", "3")
                .andExpect(redirectedUrl("/admin/room-types"))
                .andExpect(flash().attribute("message", "Room type 'Deluxe' was created."));

        assertThat(types.findAllByOrderByNameAsc()).hasSize(1);
        mvc.perform(get("/admin/room-types").with(admin))
                .andExpect(content().string(containsString("Deluxe")))
                .andExpect(content().string(containsString("120.50")));
    }

    @Test
    void blankAndBadValuesShowFriendlyMessagesAndSaveNothing() throws Exception {
        postType("/admin/room-types", "", "abc", "x")
                .andExpect(status().isOk())
                .andExpect(view().name("room-type-form"))
                .andExpect(model().attributeHasFieldErrors("form", "name", "nightlyRate", "maxGuests"))
                .andExpect(content().string(containsString("Enter a name for the room type.")))
                .andExpect(content().string(containsString("Enter a number, for example 120.00.")))
                .andExpect(content().string(containsString("Enter a whole number.")))
                .andExpect(content().string(containsString("Please check the highlighted fields.")))
                .andExpect(content().string(not(containsString("Failed to convert"))));
        assertThat(types.count()).isZero();
    }

    @Test
    void zeroRateAndHugeGuestCountsAreRefused() throws Exception {
        postType("/admin/room-types", "A", "0", "2")
                .andExpect(content().string(containsString("The nightly rate must be more than 0.")));
        postType("/admin/room-types", "A", "10.123", "2")
                .andExpect(content().string(containsString("at most 8 digits and 2 decimals")));
        postType("/admin/room-types", "A", "10", "0")
                .andExpect(content().string(containsString("A room must sleep at least 1 guest.")));
        postType("/admin/room-types", "A", "10", "21")
                .andExpect(content().string(containsString("Max guests can be at most 20.")));
        assertThat(types.count()).isZero();
    }

    @Test
    void aTakenNameIsShownOnTheNameField() throws Exception {
        saveType("Standard");

        postType("/admin/room-types", "standard", "50", "2")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("form", "name", "taken"))
                .andExpect(content().string(containsString("A room type named &#39;standard&#39; already exists.")));
        assertThat(types.count()).isEqualTo(1);
    }

    @Test
    void editingShowsTheCurrentValuesAndSaves() throws Exception {
        RoomType type = saveType("Standard");

        mvc.perform(get("/admin/room-types/" + type.getId() + "/edit").with(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Standard\"")))
                .andExpect(content().string(containsString("value=\"80.00\"")));

        postType("/admin/room-types/" + type.getId(), "Standard", "95", "2")
                .andExpect(redirectedUrl("/admin/room-types"))
                .andExpect(flash().attribute("message", "Room type 'Standard' was saved."));
        assertThat(types.findById(type.getId()).orElseThrow().getNightlyRate()).isEqualByComparingTo("95.00");
    }

    @Test
    void deactivatingATypeWithActiveRoomsShowsAClearMessage() throws Exception {
        RoomType type = saveType("Standard");
        rooms.saveAndFlush(new Room("101", 1, type));

        mvc.perform(post("/admin/room-types/" + type.getId() + "/deactivate").with(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/room-types"))
                .andExpect(flash().attribute("error", "The room type 'Standard' cannot be deactivated while it has 1 "
                        + "active room. Deactivate that room first."));
        assertThat(types.findById(type.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void aTypeCanBeDeactivatedAndReactivatedFromTheList() throws Exception {
        RoomType type = saveType("Standard");

        mvc.perform(post("/admin/room-types/" + type.getId() + "/deactivate").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room type deactivated."));
        mvc.perform(get("/admin/room-types").with(admin))
                .andExpect(content().string(containsString("Deactivated")))
                .andExpect(content().string(containsString("/reactivate")));

        mvc.perform(post("/admin/room-types/" + type.getId() + "/reactivate").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room type reactivated."));
        assertThat(types.findById(type.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void roomTypePostsNeedACsrfToken() throws Exception {
        mvc.perform(post("/admin/room-types").with(admin).param("name", "X").param("nightlyRate", "1")
                        .param("maxGuests", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expired"));
        assertThat(types.count()).isZero();
    }

    // ---- rooms ----

    @Test
    void creatingARoomShowsItInTheList() throws Exception {
        RoomType type = saveType("Standard");

        postRoom("/admin/rooms", "a-1", "2", String.valueOf(type.getId()))
                .andExpect(redirectedUrl("/admin/rooms"))
                .andExpect(flash().attribute("message", "Room A-1 was created."));

        mvc.perform(get("/admin/rooms").with(admin))
                .andExpect(content().string(containsString("A-1")))
                .andExpect(content().string(containsString("Standard")))
                .andExpect(content().string(containsString("Available")));
    }

    @Test
    void theRoomFormOffersOnlyActiveTypes() throws Exception {
        saveType("Standard");
        RoomType closed = saveType("Closed");
        closed.deactivate();
        types.saveAndFlush(closed);

        mvc.perform(get("/admin/rooms/new").with(admin))
                .andExpect(content().string(containsString(">Standard</option>")))
                .andExpect(content().string(not(containsString("Closed"))));
    }

    @Test
    void badRoomValuesShowFriendlyMessages() throws Exception {
        postRoom("/admin/rooms", "", "", "")
                .andExpect(status().isOk())
                .andExpect(view().name("room-form"))
                .andExpect(model().attributeHasFieldErrors("form", "roomNumber", "floor", "roomTypeId"))
                .andExpect(content().string(containsString("Enter the room number.")))
                .andExpect(content().string(containsString("Enter the floor.")))
                .andExpect(content().string(containsString("Choose a room type.")));
        postRoom("/admin/rooms", "no spaces!", "abc", "x")
                .andExpect(content().string(containsString("Use 1 to 10 letters, numbers or dashes.")))
                .andExpect(content().string(containsString("Enter a whole number.")))
                .andExpect(content().string(containsString("Choose one of the options.")));
        assertThat(rooms.count()).isZero();
    }

    @Test
    void aTakenRoomNumberIsShownOnTheNumberField() throws Exception {
        RoomType type = saveType("Standard");
        rooms.saveAndFlush(new Room("101", 1, type));

        postRoom("/admin/rooms", "101", "1", String.valueOf(type.getId()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("form", "roomNumber", "taken"))
                .andExpect(content().string(containsString("Room 101 already exists.")));
        assertThat(rooms.count()).isEqualTo(1);
    }

    @Test
    void aDeactivatedTypeIsRefusedOnTheTypeField() throws Exception {
        RoomType closed = saveType("Closed");
        closed.deactivate();
        types.saveAndFlush(closed);

        postRoom("/admin/rooms", "101", "1", String.valueOf(closed.getId()))
                .andExpect(model().attributeHasFieldErrorCode("form", "roomTypeId", "inactive"))
                .andExpect(content().string(containsString("is deactivated")));
        assertThat(rooms.count()).isZero();
    }

    @Test
    void editingARoomSavesTheChanges() throws Exception {
        RoomType type = saveType("Standard");
        Room room = rooms.saveAndFlush(new Room("101", 1, type));

        mvc.perform(get("/admin/rooms/" + room.getId() + "/edit").with(admin))
                .andExpect(content().string(containsString("value=\"101\"")));
        postRoom("/admin/rooms/" + room.getId(), "102", "3", String.valueOf(type.getId()))
                .andExpect(redirectedUrl("/admin/rooms"))
                .andExpect(flash().attribute("message", "Room 102 was saved."));

        Room saved = rooms.findWithTypeById(room.getId()).orElseThrow();
        assertThat(saved.getRoomNumber()).isEqualTo("102");
        assertThat(saved.getFloor()).isEqualTo(3);
    }

    @Test
    void roomStatusAndActiveButtonsWork() throws Exception {
        RoomType type = saveType("Standard");
        Room room = rooms.saveAndFlush(new Room("101", 1, type));
        String base = "/admin/rooms/" + room.getId();

        mvc.perform(post(base + "/out-of-service").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room marked out of service."));
        mvc.perform(get("/admin/rooms").with(admin))
                .andExpect(content().string(containsString("Out of service")))
                .andExpect(content().string(containsString("Mark available")));

        mvc.perform(post(base + "/available").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room marked available."));
        mvc.perform(post(base + "/deactivate").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room deactivated."));
        mvc.perform(post(base + "/out-of-service").with(admin).with(csrf()))
                .andExpect(flash().attribute("error",
                        "Room 101 is deactivated. Reactivate it before changing its status."));
        mvc.perform(post(base + "/reactivate").with(admin).with(csrf()))
                .andExpect(flash().attribute("message", "Room reactivated."));
    }

    @Test
    void flashMessagesAppearOnTheListPage() throws Exception {
        mvc.perform(get("/admin/rooms").with(admin).flashAttr("message", "Hello <b>there</b>"))
                .andExpect(content().string(containsString("Hello &lt;b&gt;there&lt;/b&gt;")));
    }
}
