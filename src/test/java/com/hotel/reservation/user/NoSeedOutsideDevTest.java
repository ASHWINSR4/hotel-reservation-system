package com.hotel.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import com.hotel.reservation.user.repository.UserRepository;

/** Without the dev profile (the default), no test users or seeder exist. */
@SpringBootTest
class NoSeedOutsideDevTest {

    @Autowired
    private ApplicationContext context;
    @Autowired
    private UserRepository users;

    @Test
    void seederIsNotCreated() {
        assertThat(context.getBeansOfType(DevUserSeeder.class)).isEmpty();
    }

    @Test
    void noUsersExist() {
        assertThat(users.count()).isZero();
    }
}
