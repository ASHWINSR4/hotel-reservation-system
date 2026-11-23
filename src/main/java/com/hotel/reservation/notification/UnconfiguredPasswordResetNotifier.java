package com.hotel.reservation.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Every profile except dev, until the email service is built (feature/notifications).
 * It never writes the link or the address to the log, because a link in a log is a working password reset.
 */
@Component
@Profile("!dev")
public class UnconfiguredPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(UnconfiguredPasswordResetNotifier.class);

    @Override
    public void sendResetLink(String email, String resetLink) {
        log.warn("A password reset was requested but no email sender is configured, so nothing was sent.");
    }
}
