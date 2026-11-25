package com.hotel.reservation.user.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** app.password-reset.* settings. */
@Component
@ConfigurationProperties(prefix = "app.password-reset")
public class PasswordResetProperties {

    /** How long a reset link works. */
    private Duration tokenTtl = Duration.ofMinutes(30);

    public Duration getTokenTtl() {
        return tokenTtl;
    }

    public void setTokenTtl(Duration tokenTtl) {
        this.tokenTtl = tokenTtl;
    }
}
