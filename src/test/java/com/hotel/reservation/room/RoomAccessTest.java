package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.room.dto.RoomForm;
import com.hotel.reservation.room.dto.RoomTypeForm;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.room.service.RoomService;
import com.hotel.reservation.room.service.RoomTypeService;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.security.AppUserDetails;

/** Admins manage rooms; receptionists only look; everyone else gets 403. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomAccessTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private RoomTypeRepository typeRepository;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private RoomTypeService types;
    @Autowired
    private RoomService rooms;

    private static RequestPostProcessor as(Role role) {
        return user(new AppUserDetails(new UserProfile("Test User", "someone@test.example", null, "unused", role)));
    }

    private Long typeId() {
        return typeRepository.saveAndFlush(new RoomType("Standard", null, new BigDecimal("80.00"), 2, null)).getId();
    }

    private Long roomId() {
        RoomType type = typeRepository.saveAndFlush(new RoomType("Deluxe", null, new BigDecimal("80.00"), 2, null));
        return roomRepository.saveAndFlush(new Room("101", 1, type)).getId();
    }

    // ---- admin pages ----

    static Stream<String> adminPages() {
        return Stream.of("/admin/room-types", "/admin/room-types/new", "/admin/rooms", "/admin/rooms/new");
    }

    @ParameterizedTest
    @MethodSource("adminPages")
    void adminCanOpenTheAdminPages(String url) throws Exception {
        mvc.perform(get(url).with(as(Role.ADMIN))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @MethodSource("adminPages")
    void receptionistCannotOpenTheAdminPages(String url) throws Exception {
        mvc.perform(get(url).with(as(Role.RECEPTIONIST))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @MethodSource("adminPages")
    void customersAndHousekeepingCannotOpenTheAdminPages(String url) throws Exception {
        mvc.perform(get(url).with(as(Role.CUSTOMER))).andExpect(status().isForbidden());
        mvc.perform(get(url).with(as(Role.HOUSEKEEPING))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @MethodSource("adminPages")
    void visitorsAreSentToSignIn(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void editPagesAreAdminOnly() throws Exception {
        Long typeId = typeId();
        Long roomId = roomId();
        for (String url : new String[] { "/admin/room-types/" + typeId + "/edit", "/admin/rooms/" + roomId + "/edit" }) {
            mvc.perform(get(url).with(as(Role.ADMIN))).andExpect(status().isOk());
            mvc.perform(get(url).with(as(Role.RECEPTIONIST))).andExpect(status().isForbidden());
            mvc.perform(get(url).with(as(Role.CUSTOMER))).andExpect(status().isForbidden());
        }
    }

    // ---- changes are admin only too ----

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
    void nobodyButAnAdminCanChangeAnything(Role role) throws Exception {
        Long typeId = typeId();
        Long roomId = roomId();
        String[] urls = { "/admin/room-types", "/admin/room-types/" + typeId, "/admin/room-types/" + typeId + "/deactivate",
                "/admin/room-types/" + typeId + "/reactivate", "/admin/rooms", "/admin/rooms/" + roomId,
                "/admin/rooms/" + roomId + "/deactivate", "/admin/rooms/" + roomId + "/reactivate",
                "/admin/rooms/" + roomId + "/out-of-service", "/admin/rooms/" + roomId + "/available" };
        for (String url : urls) {
            mvc.perform(post(url).with(as(role)).with(csrf())
                    .param("name", "Hacked").param("nightlyRate", "1.00").param("maxGuests", "2")
                    .param("roomNumber", "999").param("floor", "1").param("roomTypeId", String.valueOf(typeId)))
                    .andExpect(status().isForbidden());
        }
        assertThat(typeRepository.count()).isEqualTo(2);
        assertThat(roomRepository.count()).isEqualTo(1);
    }

    // ---- the read-only staff page ----

    @Test
    void receptionistAndAdminCanViewTheStaffRoomList() throws Exception {
        mvc.perform(get("/staff/rooms").with(as(Role.RECEPTIONIST))).andExpect(status().isOk());
        mvc.perform(get("/staff/rooms").with(as(Role.ADMIN))).andExpect(status().isOk());
    }

    @Test
    void customersAndHousekeepingCannotViewTheStaffRoomList() throws Exception {
        mvc.perform(get("/staff/rooms").with(as(Role.CUSTOMER))).andExpect(status().isForbidden());
        mvc.perform(get("/staff/rooms").with(as(Role.HOUSEKEEPING))).andExpect(status().isForbidden());
    }

    @Test
    void visitorsCannotViewTheStaffRoomList() throws Exception {
        mvc.perform(get("/staff/rooms")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void theStaffPageHasNoChangeControls() throws Exception {
        roomId();
        String page = mvc.perform(get("/staff/rooms").with(as(Role.RECEPTIONIST))).andReturn().getResponse()
                .getContentAsString();

        assertThat(page).contains("101").contains("Deluxe").contains("80.00");
        assertThat(page).doesNotContain("<form method=\"post\"").doesNotContain("/admin/room")
                .doesNotContain("Deactivate").doesNotContain("Edit");
    }

    @Test
    void theStaffPageNeverOffersChangesEvenToPostRequests() throws Exception {
        mvc.perform(post("/staff/rooms").with(as(Role.RECEPTIONIST)).with(csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---- the dashboards link to the pages ----

    @Test
    void adminDashboardLinksToTheScreens() throws Exception {
        String page = mvc.perform(get("/admin").with(as(Role.ADMIN))).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("href=\"/admin/room-types\"").contains("href=\"/admin/rooms\"");
    }

    @Test
    void staffDashboardLinksToTheReadOnlyList() throws Exception {
        String page = mvc.perform(get("/staff").with(as(Role.RECEPTIONIST))).andReturn().getResponse()
                .getContentAsString();
        assertThat(page).contains("href=\"/staff/rooms\"").doesNotContain("/admin/");
    }

    // ---- the services check the role as well ----

    @Test
    @WithMockUser(roles = "RECEPTIONIST")
    void receptionistMayReadButNotChangeInTheServices() {
        assertThat(types.findAll()).isEmpty();
        assertThat(rooms.findAll()).isEmpty();

        RoomTypeForm typeForm = new RoomTypeForm();
        typeForm.setName("X");
        typeForm.setNightlyRate(BigDecimal.TEN);
        typeForm.setMaxGuests(2);
        assertThatThrownBy(() -> types.create(typeForm)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> types.deactivate(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> rooms.create(new RoomForm())).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> rooms.markOutOfService(1L)).isInstanceOf(AccessDeniedException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "CUSTOMER", "HOUSEKEEPING" })
    void otherRolesCannotEvenReadInTheServices(String role) {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.TestingAuthenticationToken("u", "p", "ROLE_" + role));
        try {
            assertThatThrownBy(() -> types.findAll()).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> rooms.findAll()).isInstanceOf(AccessDeniedException.class);
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}
