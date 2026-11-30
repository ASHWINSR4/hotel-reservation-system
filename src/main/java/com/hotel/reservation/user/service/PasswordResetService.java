package com.hotel.reservation.user.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.notification.PasswordResetNotifier;
import com.hotel.reservation.user.model.PasswordResetToken;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.PasswordResetTokenRepository;
import com.hotel.reservation.user.repository.UserRepository;

/** Password reset (PRD 2.1, flow B): a single-use link that expires. */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final PasswordResetNotifier notifier;
    private final PasswordResetProperties properties;
    private final Clock clock;
    private final AuditService audit;
    private final String publicUrl;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder encoder,
            PasswordResetNotifier notifier, PasswordResetProperties properties, Clock clock, AuditService audit,
            @Value("${app.public-url}") String publicUrl) {
        this.users = users;
        this.tokens = tokens;
        this.encoder = encoder;
        this.notifier = notifier;
        this.properties = properties;
        this.clock = clock;
        this.audit = audit;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    /**
     * Starts a reset. Returns nothing and never fails for an unknown or deactivated email, so the
     * caller cannot tell whether an account exists.
     */
    @Transactional
    public void requestReset(String email) {
        tokens.deleteByExpiresAtBefore(clock.instant());

        Optional<UserProfile> found = users.findByEmail(UserProfile.normalise(email)).filter(UserProfile::isActive);
        if (found.isEmpty()) {
            // Recorded for admins only; the person asking still gets the same answer.
            audit.record(AuditAction.PASSWORD_RESET_REQUESTED, null, email, null, null,
                    "No active account for this email; no link created");
            return;
        }
        UserProfile user = found.get();

        // A new request replaces any earlier link.
        tokens.deleteByUser(user);
        String rawToken = newToken();
        tokens.save(new PasswordResetToken(user, hash(rawToken), clock.instant().plus(properties.getTokenTtl())));
        // The requester is not signed in, so there is no actor id. The link itself is never recorded.
        audit.record(AuditAction.PASSWORD_RESET_REQUESTED, null, user.getEmail(), "UserProfile", user.getId(),
                "Reset link created");

        try {
            notifier.sendResetLink(user.getEmail(), publicUrl + "/reset-password?token=" + rawToken);
        } catch (RuntimeException e) {
            // Sending trouble must not change the answer the user sees.
            log.error("Could not deliver a password reset link", e);
        }
    }

    @Transactional(readOnly = true)
    public boolean isTokenValid(String rawToken) {
        return findUsable(rawToken).isPresent();
    }

    /** Sets a new password and uses up every reset link for that user. */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = findUsable(rawToken).orElseThrow(InvalidResetTokenException::new);
        UserProfile user = token.getUser();
        user.changePasswordHash(encoder.encode(newPassword));
        users.save(user);
        tokens.deleteByUser(user);
    }

    private Optional<PasswordResetToken> findUsable(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(hash(rawToken))
                .filter(t -> !t.isExpired(Instant.now(clock)))
                .filter(t -> t.getUser().isActive());
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 as hex. Also used by tests to store a token they know. */
    public static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
