package com.hotel.reservation.room.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.Repository;

import com.hotel.reservation.room.model.RoomType;

/**
 * Room types are deactivated, never deleted, so this extends the empty Repository interface and has
 * no delete methods. Do not change it to JpaRepository or CrudRepository.
 */
public interface RoomTypeRepository extends Repository<RoomType, Long> {

    RoomType saveAndFlush(RoomType type);

    Optional<RoomType> findById(Long id);

    List<RoomType> findAllByOrderByNameAsc();

    List<RoomType> findByActiveTrueOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    long count();
}
