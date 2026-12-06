package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomStatus;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.service.DuplicateRoomNumberException;
import com.hotel.reservation.room.service.InactiveRoomTypeException;

class RoomServiceTest extends AbstractRoomServiceTest {

    private RoomType standard;

    @org.junit.jupiter.api.BeforeEach
    void createStandardType() {
        standard = createType("Standard");
    }

    private Room createRoom(String number) {
        return rooms.create(roomForm(number, 1, standard.getId()));
    }

    @Test
    void createStoresAnAvailableActiveRoomWithTheNumberInCapitals() {
        Room room = rooms.create(roomForm(" a-12 ", 2, standard.getId()));

        assertThat(room.getId()).isNotNull();
        assertThat(room.getRoomNumber()).isEqualTo("A-12");
        assertThat(room.getFloor()).isEqualTo(2);
        assertThat(room.getRoomType().getName()).isEqualTo("Standard");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.AVAILABLE);
        assertThat(room.isActive()).isTrue();
        assertThat(room.getCreatedBy()).isEqualTo("adam@test.example");
    }

    @Test
    void roomNumberMustBeUniqueIgnoringLetterCase() {
        createRoom("a1");

        assertThatThrownBy(() -> createRoom(" A1 "))
                .isInstanceOf(DuplicateRoomNumberException.class)
                .hasMessage("Room A1 already exists.");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "12 34", "room#1", "01234567890", "<b>" })
    void badRoomNumbersAreRejected(String number) {
        assertThatThrownBy(() -> createRoom(number)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void floorMustBeInRange() {
        assertThatThrownBy(() -> rooms.create(roomForm("1", 101, standard.getId())))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("between -5 and 100");
        assertThatThrownBy(() -> rooms.create(roomForm("2", -6, standard.getId())))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(rooms.create(roomForm("B1", -1, standard.getId())).getFloor()).isEqualTo(-1);
    }

    @Test
    void roomNeedsAnExistingActiveType() {
        assertThatThrownBy(() -> rooms.create(roomForm("1", 1, null))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> rooms.create(roomForm("1", 1, 999_999L)))
                .isInstanceOf(ResourceNotFoundException.class);

        RoomType closed = createType("Closed");
        types.deactivate(closed.getId());
        assertThatThrownBy(() -> rooms.create(roomForm("1", 1, closed.getId())))
                .isInstanceOf(InactiveRoomTypeException.class)
                .hasMessageContaining("'Closed' is deactivated");
    }

    @Test
    void createWritesAnAuditEntryWithTheActor() {
        Room room = createRoom("101");

        AuditLog entry = auditFor("Room", room.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.ROOM_CREATED);
        assertThat(entry.getActorUserId()).isEqualTo(admin.getId());
        assertThat(entry.getActorEmail()).isEqualTo("adam@test.example");
        assertThat(entry.getDetails()).isEqualTo("Created room 101 (floor 1, Standard)");
    }

    @Test
    void refusedCreateWritesNoAuditEntry() {
        createRoom("101");
        long before = audit.latest(0).getTotalElements();

        assertThatThrownBy(() -> createRoom("101")).isInstanceOf(DuplicateRoomNumberException.class);

        assertThat(audit.latest(0).getTotalElements()).isEqualTo(before);
    }

    @Test
    void updateChangesTheRoomAndAuditsWhatChanged() {
        Room room = createRoom("101");
        RoomType deluxe = createType("Deluxe");

        rooms.update(room.getId(), roomForm("105", 2, deluxe.getId()));

        Room saved = rooms.get(room.getId());
        assertThat(saved.getRoomNumber()).isEqualTo("105");
        assertThat(saved.getFloor()).isEqualTo(2);
        assertThat(saved.getRoomType().getName()).isEqualTo("Deluxe");
        AuditLog entry = auditFor("Room", room.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.ROOM_UPDATED);
        assertThat(entry.getDetails()).contains("number 101 -> 105").contains("floor 1 -> 2")
                .contains("type 'Standard' -> 'Deluxe'");
    }

    @Test
    void updateWithNothingChangedWritesNoAuditEntry() {
        Room room = createRoom("101");

        rooms.update(room.getId(), roomForm("101", 1, standard.getId()));

        assertThat(auditFor("Room", room.getId())).hasSize(1);
    }

    @Test
    void updateCannotTakeAnotherRoomsNumberButMayKeepItsOwn() {
        createRoom("101");
        Room other = createRoom("102");

        assertThatThrownBy(() -> rooms.update(other.getId(), roomForm("101", 1, standard.getId())))
                .isInstanceOf(DuplicateRoomNumberException.class);
        rooms.update(other.getId(), roomForm("102", 5, standard.getId()));
        assertThat(rooms.get(other.getId()).getFloor()).isEqualTo(5);
    }

    @Test
    void updateCannotMoveARoomToADeactivatedType() {
        Room room = createRoom("101");
        RoomType closed = createType("Closed");
        types.deactivate(closed.getId());

        assertThatThrownBy(() -> rooms.update(room.getId(), roomForm("101", 1, closed.getId())))
                .isInstanceOf(InactiveRoomTypeException.class);
    }

    @Test
    void deactivateAndReactivateAreAuditedAndKeepTheRow() {
        Room room = createRoom("101");

        rooms.deactivate(room.getId());
        assertThat(rooms.get(room.getId()).isActive()).isFalse();
        assertThat(rooms.findAll()).extracting(Room::getRoomNumber).contains("101");

        rooms.reactivate(room.getId());
        assertThat(rooms.get(room.getId()).isActive()).isTrue();

        assertThat(auditFor("Room", room.getId())).extracting(AuditLog::getAction)
                .containsExactly(AuditAction.ROOM_REACTIVATED, AuditAction.ROOM_DEACTIVATED, AuditAction.ROOM_CREATED);
    }

    @Test
    void reactivatingNeedsAnActiveType() {
        Room room = createRoom("101");
        rooms.deactivate(room.getId());
        types.deactivate(standard.getId());

        assertThatThrownBy(() -> rooms.reactivate(room.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Reactivate the room type first");

        types.reactivate(standard.getId());
        rooms.reactivate(room.getId());
        assertThat(rooms.get(room.getId()).isActive()).isTrue();
    }

    @Test
    void doingTheSameThingTwiceIsRefused() {
        Room room = createRoom("101");

        assertThatThrownBy(() -> rooms.reactivate(room.getId())).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> rooms.markAvailable(room.getId())).isInstanceOf(BusinessRuleException.class);
        rooms.markOutOfService(room.getId());
        assertThatThrownBy(() -> rooms.markOutOfService(room.getId())).isInstanceOf(BusinessRuleException.class);
        rooms.deactivate(room.getId());
        assertThatThrownBy(() -> rooms.deactivate(room.getId())).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void outOfServiceAndBackAreAudited() {
        Room room = createRoom("101");

        rooms.markOutOfService(room.getId());
        assertThat(rooms.get(room.getId()).getStatus()).isEqualTo(RoomStatus.OUT_OF_SERVICE);
        rooms.markAvailable(room.getId());
        assertThat(rooms.get(room.getId()).getStatus()).isEqualTo(RoomStatus.AVAILABLE);

        assertThat(auditFor("Room", room.getId())).extracting(AuditLog::getAction)
                .containsExactly(AuditAction.ROOM_MARKED_AVAILABLE, AuditAction.ROOM_MARKED_OUT_OF_SERVICE,
                        AuditAction.ROOM_CREATED);
    }

    @Test
    void aDeactivatedRoomCannotChangeStatus() {
        Room room = createRoom("101");
        rooms.deactivate(room.getId());

        assertThatThrownBy(() -> rooms.markOutOfService(room.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Reactivate it");
    }

    @Test
    void roomsAreListedByFloorThenNumber() {
        rooms.create(roomForm("201", 2, standard.getId()));
        rooms.create(roomForm("102", 1, standard.getId()));
        rooms.create(roomForm("101", 1, standard.getId()));

        assertThat(rooms.findAll()).extracting(Room::getRoomNumber).containsExactly("101", "102", "201");
    }

    @Test
    void unknownRoomIsNotFound() {
        assertThatThrownBy(() -> rooms.get(999_999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> rooms.deactivate(999_999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rowsAreNeverDeleted() {
        assertThat(RoomRepository.class.getMethods()).extracting(Method::getName)
                .noneMatch(name -> name.startsWith("delete") || name.startsWith("remove"));
    }
}
