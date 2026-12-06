package com.hotel.reservation.room;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.repository.RoomRepository;
import com.hotel.reservation.room.repository.RoomTypeRepository;

/**
 * Creates three room types and a few rooms so the screens can be tried quickly. Runs in the dev
 * profile only, and only when there are no room types yet. It goes straight to the repositories,
 * so it writes no audit entries.
 */
@Component
@Profile("dev")
public class DevRoomSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevRoomSeeder.class);

    private final RoomTypeRepository types;
    private final RoomRepository rooms;

    public DevRoomSeeder(RoomTypeRepository types, RoomRepository rooms) {
        this.types = types;
        this.rooms = rooms;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (types.count() > 0) {
            return;
        }
        RoomType standard = types.saveAndFlush(new RoomType("Standard", "A comfortable room for one or two guests.",
                new BigDecimal("80.00"), 2, "Wi-Fi, air conditioning"));
        RoomType deluxe = types.saveAndFlush(new RoomType("Deluxe", "A larger room with a view.",
                new BigDecimal("120.00"), 3, "Wi-Fi, air conditioning, minibar, balcony"));
        RoomType suite = types.saveAndFlush(new RoomType("Suite", "A suite with a separate living area.",
                new BigDecimal("220.00"), 4, "Wi-Fi, air conditioning, minibar, lounge, bathtub"));

        for (String number : new String[] { "101", "102", "103", "104" }) {
            rooms.saveAndFlush(new Room(number, 1, standard));
        }
        for (String number : new String[] { "201", "202" }) {
            rooms.saveAndFlush(new Room(number, 2, deluxe));
        }
        Room outOfService = new Room("203", 2, deluxe);
        outOfService.markOutOfService();
        rooms.saveAndFlush(outOfService);
        for (String number : new String[] { "301", "302" }) {
            rooms.saveAndFlush(new Room(number, 3, suite));
        }
        log.info("Seeded dev room types and rooms");
    }
}
