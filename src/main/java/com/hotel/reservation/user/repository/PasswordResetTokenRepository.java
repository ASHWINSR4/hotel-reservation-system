package com.hotel.reservation.user.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hotel.reservation.user.model.PasswordResetToken;
import com.hotel.reservation.user.model.UserProfile;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    void deleteByUser(UserProfile user);

    void deleteByExpiresAtBefore(Instant cutoff);
}
