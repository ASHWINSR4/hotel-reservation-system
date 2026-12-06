package com.hotel.reservation.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;

public interface UserRepository extends JpaRepository<UserProfile, Long> {

    /** Emails are stored lower case, so pass them through UserProfile.normalise first. */
    Optional<UserProfile> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);
}
