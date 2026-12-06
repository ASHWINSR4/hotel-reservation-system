package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditLog;
import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.exception.ResourceNotFoundException;
import com.hotel.reservation.room.dto.RoomTypeForm;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomTypeRepository;
import com.hotel.reservation.room.service.DuplicateRoomTypeNameException;

class RoomTypeServiceTest extends AbstractRoomServiceTest {

    @Autowired
    private RoomTypeRepository repository;

    @Test
    void createStoresTheTypeActiveWithTwoDecimalRate() {
        RoomTypeForm form = typeForm("  Deluxe ", "120", 3);
        form.setDescription("  Big room ");
        form.setAmenities("");

        RoomType type = types.create(form);

        assertThat(type.getId()).isNotNull();
        assertThat(type.getName()).isEqualTo("Deluxe");
        assertThat(type.getDescription()).isEqualTo("Big room");
        assertThat(type.getAmenities()).isNull();
        assertThat(type.getNightlyRate()).isEqualByComparingTo("120.00");
        assertThat(type.getNightlyRate().scale()).isEqualTo(2);
        assertThat(type.getMaxGuests()).isEqualTo(3);
        assertThat(type.isActive()).isTrue();
        assertThat(type.getCreatedAt()).isNotNull();
        assertThat(type.getCreatedBy()).isEqualTo("adam@test.example");
    }

    @Test
    void nameMustBeUniqueIgnoringLetterCase() {
        createType("Standard");

        assertThatThrownBy(() -> types.create(typeForm(" STANDARD ", "90.00", 2)))
                .isInstanceOf(DuplicateRoomTypeNameException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void blankNameIsRejected() {
        assertThatThrownBy(() -> types.create(typeForm("   ", "90.00", 2))).isInstanceOf(BusinessRuleException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "0", "0.00", "-1", "-0.01" })
    void rateMustBePositive(String rate) {
        assertThatThrownBy(() -> types.create(typeForm("Cheap", rate, 2)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("more than 0");
    }

    @Test
    void rateCannotHaveMoreThanTwoDecimalsOrBeHuge() {
        assertThatThrownBy(() -> types.create(typeForm("A", "10.005", 2))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> types.create(typeForm("B", "100000000.00", 2)))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(types.create(typeForm("C", "10.50", 2)).getNightlyRate()).isEqualByComparingTo("10.5");
    }

    @Test
    void missingRateIsRejected() {
        RoomTypeForm form = typeForm("No rate", "1", 2);
        form.setNightlyRate(null);
        assertThatThrownBy(() -> types.create(form)).isInstanceOf(BusinessRuleException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1, 21 })
    void maxGuestsMustBeBetweenOneAndTwenty(int guests) {
        assertThatThrownBy(() -> types.create(typeForm("Odd", "50.00", guests)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("between 1 and 20");
    }

    @Test
    void createWritesAnAuditEntryWithTheActor() {
        RoomType type = types.create(typeForm("Deluxe", "120.00", 3));

        AuditLog entry = auditFor("RoomType", type.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.ROOM_TYPE_CREATED);
        assertThat(entry.getActorUserId()).isEqualTo(admin.getId());
        assertThat(entry.getActorEmail()).isEqualTo("adam@test.example");
        assertThat(entry.getDetails()).contains("Deluxe").contains("120.00");
    }

    @Test
    void refusedCreateWritesNoAuditEntry() {
        long before = audit.latest(0).getTotalElements();

        assertThatThrownBy(() -> types.create(typeForm("Bad", "0", 2))).isInstanceOf(BusinessRuleException.class);

        assertThat(audit.latest(0).getTotalElements()).isEqualTo(before);
    }

    @Test
    void updateChangesTheTypeAndAuditsWhatChanged() {
        RoomType type = createType("Standard");

        RoomTypeForm form = typeForm("Standard Plus", "110.00", 3);
        types.update(type.getId(), form);

        RoomType saved = types.get(type.getId());
        assertThat(saved.getName()).isEqualTo("Standard Plus");
        assertThat(saved.getNightlyRate()).isEqualByComparingTo("110.00");
        AuditLog entry = auditFor("RoomType", type.getId()).get(0);
        assertThat(entry.getAction()).isEqualTo(AuditAction.ROOM_TYPE_UPDATED);
        assertThat(entry.getDetails()).contains("name 'Standard' -> 'Standard Plus'")
                .contains("rate 100.00 -> 110.00").contains("max guests 2 -> 3");
    }

    @Test
    void updateWithNothingChangedWritesNoAuditEntry() {
        RoomType type = createType("Standard");

        types.update(type.getId(), RoomTypeForm.from(type));

        assertThat(auditFor("RoomType", type.getId())).hasSize(1);
    }

    @Test
    void updateCannotTakeAnotherTypesName() {
        createType("Standard");
        RoomType deluxe = createType("Deluxe");

        assertThatThrownBy(() -> types.update(deluxe.getId(), typeForm("standard", "100.00", 2)))
                .isInstanceOf(DuplicateRoomTypeNameException.class);
    }

    @Test
    void updateMayChangeTheLetterCaseOfItsOwnName() {
        RoomType type = createType("Standard");

        types.update(type.getId(), typeForm("STANDARD", "100.00", 2));

        assertThat(types.get(type.getId()).getName()).isEqualTo("STANDARD");
    }

    @Test
    void updateRejectsAnUnusableRate() {
        RoomType type = createType("Standard");

        assertThatThrownBy(() -> types.update(type.getId(), typeForm("Standard", "-5", 2)))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(types.get(type.getId()).getNightlyRate()).isEqualByComparingTo(new BigDecimal("100.00"));
    }

    @Test
    void unknownTypeIsNotFound() {
        assertThatThrownBy(() -> types.get(999_999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> types.deactivate(999_999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void typeWithoutActiveRoomsCanBeDeactivatedAndReactivatedWithAudit() {
        RoomType type = createType("Standard");

        types.deactivate(type.getId());
        assertThat(types.get(type.getId()).isActive()).isFalse();
        assertThat(types.findActive()).doesNotContain(type);
        assertThat(types.findAll()).contains(type);

        types.reactivate(type.getId());
        assertThat(types.get(type.getId()).isActive()).isTrue();

        assertThat(auditFor("RoomType", type.getId())).extracting(AuditLog::getAction)
                .containsExactly(AuditAction.ROOM_TYPE_REACTIVATED, AuditAction.ROOM_TYPE_DEACTIVATED,
                        AuditAction.ROOM_TYPE_CREATED);
    }

    @Test
    void typeWithActiveRoomsCannotBeDeactivated() {
        RoomType type = createType("Standard");
        rooms.create(roomForm("101", 1, type.getId()));
        rooms.create(roomForm("102", 1, type.getId()));

        assertThatThrownBy(() -> types.deactivate(type.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The room type 'Standard' cannot be deactivated while it has 2 active rooms. "
                        + "Deactivate those rooms first.");

        assertThat(types.get(type.getId()).isActive()).isTrue();
        assertThat(auditFor("RoomType", type.getId())).extracting(AuditLog::getAction)
                .containsExactly(AuditAction.ROOM_TYPE_CREATED);
    }

    @Test
    void oneActiveRoomUsesTheSingularMessage() {
        RoomType type = createType("Standard");
        rooms.create(roomForm("101", 1, type.getId()));

        assertThatThrownBy(() -> types.deactivate(type.getId()))
                .hasMessageContaining("1 active room.")
                .hasMessageContaining("Deactivate that room first");
    }

    @Test
    void deactivatedRoomsDoNotBlockDeactivatingTheType() {
        RoomType type = createType("Standard");
        Long roomId = rooms.create(roomForm("101", 1, type.getId())).getId();
        rooms.deactivate(roomId);

        types.deactivate(type.getId());

        assertThat(types.get(type.getId()).isActive()).isFalse();
    }

    @Test
    void deactivatingTwiceOrReactivatingAnActiveTypeIsRefused() {
        RoomType type = createType("Standard");

        assertThatThrownBy(() -> types.reactivate(type.getId())).isInstanceOf(BusinessRuleException.class);
        types.deactivate(type.getId());
        assertThatThrownBy(() -> types.deactivate(type.getId())).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rowsAreNeverDeleted() {
        assertThat(RoomTypeRepository.class.getMethods()).extracting(Method::getName)
                .noneMatch(name -> name.startsWith("delete") || name.startsWith("remove"));
        assertThat(repository.count()).isZero();
        createType("Standard");
        assertThat(repository.count()).isEqualTo(1);
    }
}
