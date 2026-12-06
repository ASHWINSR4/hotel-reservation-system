package com.hotel.reservation.room;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.room.dto.RoomForm;
import com.hotel.reservation.room.dto.RoomTypeForm;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.service.RoomService;
import com.hotel.reservation.room.service.RoomTypeService;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.security.AppUserDetails;

/** Service tests run as a signed-in admin, so audit entries carry a real actor. Each test is rolled back. */
@SpringBootTest
@Transactional
abstract class AbstractRoomServiceTest {

    @Autowired
    protected RoomTypeService types;
    @Autowired
    protected RoomService rooms;
    @Autowired
    protected AuditService audit;
    @Autowired
    private UserRepository users;

    protected UserProfile admin;

    @BeforeEach
    void signInAsAdmin() {
        admin = users.save(new UserProfile("Adam Admin", "adam@test.example", null, "not-a-real-hash", Role.ADMIN));
        AppUserDetails principal = new AppUserDetails(admin);
        SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                        principal.getAuthorities()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    protected static RoomTypeForm typeForm(String name, String rate, int maxGuests) {
        RoomTypeForm form = new RoomTypeForm();
        form.setName(name);
        form.setNightlyRate(new BigDecimal(rate));
        form.setMaxGuests(maxGuests);
        return form;
    }

    protected static RoomForm roomForm(String number, int floor, Long typeId) {
        RoomForm form = new RoomForm();
        form.setRoomNumber(number);
        form.setFloor(floor);
        form.setRoomTypeId(typeId);
        return form;
    }

    protected RoomType createType(String name) {
        return types.create(typeForm(name, "100.00", 2));
    }

    /** Audit entries about one record, newest first. The tests write the newest entries in the table. */
    protected List<AuditLog> auditFor(String entityType, Long entityId) {
        return audit.latest(0).getContent().stream()
                .filter(e -> entityType.equals(e.getEntityType()) && entityId.equals(e.getEntityId()))
                .toList();
    }
}
