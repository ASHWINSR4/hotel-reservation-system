package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

import jakarta.validation.Validator;

/** The rules of the local profile bootstrap, run by hand against the default H2 database. */
@SpringBootTest
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class LocalAccountBootstrapTest {

    private static final String ADMIN = "boss@test.example";
    private static final String ADMIN_PASSWORD = "Admin-Secret-1";
    private static final String DESK = "desk@test.example";
    private static final String DESK_PASSWORD = "Desk-Secret-2";

    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;
    @Autowired
    private Validator validator;
    @Autowired
    private ApplicationContext context;

    @Test
    void bootstrapDoesNotExistOutsideTheLocalProfile() {
        assertThat(context.getBeansOfType(LocalAccountBootstrap.class)).isEmpty();
    }

    @Test
    void createsBothAccountsWithBcryptHashes() {
        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        assertAccount(ADMIN, ADMIN_PASSWORD, Role.ADMIN);
        assertAccount(DESK, DESK_PASSWORD, Role.RECEPTIONIST);
        assertThat(users.count()).isEqualTo(2);
    }

    @Test
    void emailsAreStoredNormalised() {
        bootstrap("  Boss@Test.Example ", ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        assertThat(users.findByEmail(ADMIN)).isPresent();
    }

    @Test
    void runningAgainChangesNothing() {
        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);
        String adminHash = hashOf(ADMIN);
        String deskHash = hashOf(DESK);

        bootstrap(ADMIN, "Changed-Secret-3", DESK, "Changed-Secret-4");

        assertThat(users.count()).isEqualTo(2);
        assertThat(hashOf(ADMIN)).isEqualTo(adminHash);
        assertThat(hashOf(DESK)).isEqualTo(deskHash);
    }

    @Test
    void noSecondAdminWhenOneExistsEvenIfDeactivated() {
        UserProfile first = new UserProfile("First", "first@test.example", null, encoder.encode("First-Secret-1"),
                Role.ADMIN);
        first.deactivate();
        users.save(first);

        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        assertThat(users.findByEmail(ADMIN)).isEmpty();
        assertThat(users.findByEmail(DESK)).isPresent();
    }

    @Test
    void anExistingAccountIsNeverPromotedOrChanged(CapturedOutput output) {
        users.save(new UserProfile("Guest", ADMIN, null, encoder.encode("Guest-Secret-1"), Role.CUSTOMER));
        String hash = hashOf(ADMIN);

        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        UserProfile guest = users.findByEmail(ADMIN).orElseThrow();
        assertThat(guest.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(guest.getPasswordHash()).isEqualTo(hash);
        assertThat(users.existsByRole(Role.ADMIN)).isFalse();
        assertThat(output.getAll()).contains("already belongs to a CUSTOMER account");
    }

    @Test
    void missingSettingsCreateNothing(CapturedOutput output) {
        bootstrap("", "", "", "");

        assertThat(users.count()).isZero();
        assertThat(output.getAll())
                .contains("set a valid app.bootstrap.admin.email")
                .contains("set a valid app.bootstrap.receptionist.email");
    }

    @Test
    void theExamplePlaceholderAndWeakPasswordsAreRefused(CapturedOutput output) {
        bootstrap(ADMIN, "CHANGE_ME", DESK, "weakpassword");

        assertThat(users.count()).isZero();
        assertThat(output.getAll())
                .contains("set app.bootstrap.admin.password")
                .contains("set app.bootstrap.receptionist.password")
                .doesNotContain("weakpassword");
    }

    @Test
    void anInvalidEmailIsRefused() {
        bootstrap("not-an-email", ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        assertThat(users.count()).isEqualTo(1);
        assertThat(users.findByEmail(DESK)).isPresent();
    }

    @Test
    void passwordsAndHashesAreNeverLogged(CapturedOutput output) {
        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);
        bootstrap(ADMIN, ADMIN_PASSWORD, DESK, DESK_PASSWORD);

        assertThat(output.getAll())
                .contains("Created bootstrap ADMIN account " + ADMIN)
                .doesNotContain(ADMIN_PASSWORD, DESK_PASSWORD, hashOf(ADMIN), hashOf(DESK));
    }

    private void bootstrap(String adminEmail, String adminPassword, String deskEmail, String deskPassword) {
        new LocalAccountBootstrap(users, encoder, validator, adminEmail, adminPassword, deskEmail, deskPassword)
                .run(new DefaultApplicationArguments());
    }

    private void assertAccount(String email, String password, Role role) {
        UserProfile user = users.findByEmail(email).orElseThrow();
        assertThat(user.getRole()).isEqualTo(role);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getPasswordHash()).startsWith("$2");
        assertThat(encoder.matches(password, user.getPasswordHash())).isTrue();
    }

    private String hashOf(String email) {
        return users.findByEmail(email).orElseThrow().getPasswordHash();
    }
}
