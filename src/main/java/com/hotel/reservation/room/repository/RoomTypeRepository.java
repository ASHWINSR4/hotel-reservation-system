package com.hotel.reservation.room.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.hotel.reservation.room.model.RoomType;

/**
 * Room types are deactivated, never deleted, so this extends the empty Repository interface and has
 * no delete methods. Do not change it to JpaRepository or CrudRepository.
 */
public interface RoomTypeRepository extends Repository<RoomType, Long> {

    RoomType saveAndFlush(RoomType type);

    Optional<RoomType> findById(Long id);

    /**
     * Loads the room type and locks its row until the transaction ends. Booking takes this lock before
     * it counts free rooms, so two guests cannot both take the last one.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RoomType t where t.id = :id")
    Optional<RoomType> findByIdForUpdate(@Param("id") Long id);

    List<RoomType> findAllByOrderByNameAsc();

    List<RoomType> findByActiveTrueOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    long count();
}
