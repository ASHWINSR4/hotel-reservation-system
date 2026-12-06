package com.hotel.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;

/**
 * Nothing is seeded in the local profile. Only the packaged application.properties is read and the
 * database is H2, so a developer's application-local.properties and MySQL are never touched.
 */
@SpringBootTest(args = {
        "--spring.config.location=classpath:/application.properties",
        "--spring.datasource.url=jdbc:h2:mem:local-no-room-seed-test;DB_CLOSE_DELAY=-1",
        "--spring.datasource.driver-class-name=org.h2.Driver"
})
@ActiveProfiles("local")
class NoRoomSeedOutsideDevTest {

    @Autowired
    private ApplicationContext context;
    @Autowired
    private RoomTypeRepository types;
    @Autowired
    private RoomRepository rooms;

    @Test
    void localProfileSeedsNothing() {
        assertThat(context.getBeansOfType(DevRoomSeeder.class)).isEmpty();
        assertThat(types.count()).isZero();
        assertThat(rooms.count()).isZero();
    }
}
