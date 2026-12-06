package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomStatus;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;

/** The dev profile seeds three room types and a few rooms. */
@SpringBootTest
@ActiveProfiles("dev")
class DevSeedRoomsTest {

    @Autowired
    private ApplicationContext context;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;

    @Test
    void threeRoomTypesAreSeeded() {
        assertThat(context.getBeansOfType(DevRoomSeeder.class)).hasSize(1);
        assertThat(types.findAllByOrderByNameAsc()).extracting(RoomType::getName)
                .containsExactly("Deluxe", "Standard", "Suite");
        assertThat(types.findAllByOrderByNameAsc()).allMatch(RoomType::isActive)
                .allMatch(t -> t.getNightlyRate().signum() > 0);
    }

    @Test
    void roomsAreSeededWithValidNumbersAndOneOutOfService() {
        assertThat(rooms.count()).isEqualTo(9);
        assertThat(rooms.findAllWithType()).extracting(Room::getRoomNumber)
                .containsExactly("101", "102", "103", "104", "201", "202", "203", "301", "302");
        assertThat(rooms.findAllWithType()).filteredOn(r -> r.getStatus() == RoomStatus.OUT_OF_SERVICE)
                .extracting(Room::getRoomNumber).containsExactly("203");
    }
}
