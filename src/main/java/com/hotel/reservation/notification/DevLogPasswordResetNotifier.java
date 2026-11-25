package com.hotel.reservation.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Dev profile only: no email is sent, the reset link is written to the log instead. */
@Component
@Profile("dev")
public class DevLogPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(DevLogPasswordResetNotifier.class);

    @Override
    public void sendResetLink(String email, String resetLink) {
        log.info("DEV ONLY: password reset link for {} -> {}", email, resetLink);
    }
}
