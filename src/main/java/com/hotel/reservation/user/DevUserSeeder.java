package com.hotel.reservation.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

/**
 * Creates one test user per role so the app can be tried out. Runs in the dev profile only,
 * so these accounts and their well-known password never exist anywhere else.
 */
@Component
@Profile("dev")
public class DevUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String password;

    public DevUserSeeder(UserRepository users, PasswordEncoder encoder,
            @Value("${app.dev-seed.password}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed("Test Customer", "customer@example.com", Role.CUSTOMER);
        seed("Test Receptionist", "receptionist@example.com", Role.RECEPTIONIST);
        seed("Test Housekeeping", "housekeeping@example.com", Role.HOUSEKEEPING);
        seed("Test Admin", "admin@example.com", Role.ADMIN);
    }

    private void seed(String name, String email, Role role) {
        if (!users.existsByEmail(email)) {
            users.save(new UserProfile(name, email, null, encoder.encode(password), role));
            log.info("Seeded dev user {} ({})", email, role);
        }
    }
}
