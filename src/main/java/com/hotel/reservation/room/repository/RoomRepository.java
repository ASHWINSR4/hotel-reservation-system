package com.hotel.reservation.room.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomStatus;
import com.hotel.reservation.room.model.RoomType;

/**
 * Rooms are deactivated, never deleted, so this extends the empty Repository interface and has no
 * delete methods. Do not change it to JpaRepository or CrudRepository.
 */
public interface RoomRepository extends Repository<Room, Long> {

    Room saveAndFlush(Room room);

    /** The room type is loaded too, because pages show it after the transaction has ended. */
    @Query("select r from Room r join fetch r.roomType where r.id = :id")
    Optional<Room> findWithTypeById(@Param("id") Long id);

    @Query("select r from Room r join fetch r.roomType order by r.floor, r.roomNumber")
    List<Room> findAllWithType();

    boolean existsByRoomNumber(String roomNumber);

    boolean existsByRoomNumberAndIdNot(String roomNumber, Long id);

    long countByRoomTypeAndActiveTrue(RoomType type);

    /** Rooms that can be booked: active and not out of service. */
    long countByRoomTypeAndActiveTrueAndStatus(RoomType type, RoomStatus status);

    long count();
}
