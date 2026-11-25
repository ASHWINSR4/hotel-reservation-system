package com.hotel.reservation.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.hotel.reservation.user.dto.RegisterForm;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

import jakarta.validation.Validator;

/**
 * Creates the first staff accounts in the local profile, from app.bootstrap.* in the git-ignored
 * application-local.properties. Existing accounts are never changed. Passwords are stored only as
 * BCrypt hashes and are never logged.
 */
@Component
@Profile("local")
public class LocalAccountBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalAccountBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final String adminEmail;
    private final String adminPassword;
    private final String receptionistEmail;
    private final String receptionistPassword;

    public LocalAccountBootstrap(UserRepository users, PasswordEncoder encoder, Validator validator,
            @Value("${app.bootstrap.admin.email:}") String adminEmail,
            @Value("${app.bootstrap.admin.password:}") String adminPassword,
            @Value("${app.bootstrap.receptionist.email:}") String receptionistEmail,
            @Value("${app.bootstrap.receptionist.password:}") String receptionistPassword) {
        this.users = users;
        this.encoder = encoder;
        this.validator = validator;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.receptionistEmail = receptionistEmail;
        this.receptionistPassword = receptionistPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Only the first admin: any existing admin, whatever the email, means there is nothing to do.
        if (!users.existsByRole(Role.ADMIN)) {
            create("Administrator", Role.ADMIN, "app.bootstrap.admin", adminEmail, adminPassword);
        }
        create("Receptionist", Role.RECEPTIONIST, "app.bootstrap.receptionist", receptionistEmail,
                receptionistPassword);
    }

    /** Creates the account unless the email is taken. A bad setting is reported and skipped. */
    private void create(String name, Role role, String prefix, String email, String password) {
        String address = UserProfile.normalise(email);
        // The same rules as the register page, so the account can sign in and the password is strong.
        if (address.isEmpty() || !validator.validateValue(RegisterForm.class, "email", address).isEmpty()) {
            log.warn("No {} account created: set a valid {}.email", role, prefix);
            return;
        }
        UserProfile existing = users.findByEmail(address).orElse(null);
        if (existing != null) {
            if (existing.getRole() != role) {
                log.warn("No {} account created: the {}.email address already belongs to a {} account", role,
                        prefix, existing.getRole());
            }
            return;
        }
        if (password.isBlank() || !validator.validateValue(RegisterForm.class, "password", password).isEmpty()) {
            log.warn("No {} account created: set {}.password to 8 to 72 characters with an uppercase letter, "
                    + "a lowercase letter and a number", role, prefix);
            return;
        }
        users.save(new UserProfile(name, address, null, encoder.encode(password), role));
        log.info("Created bootstrap {} account {}", role, address);
    }
}
