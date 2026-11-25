package com.hotel.reservation.user.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.dto.RegisterForm;
import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    /** Self-registration (PRD 2.1, flow A). The account is a CUSTOMER and active straight away. */
    @Transactional
    public UserProfile register(RegisterForm form) {
        String email = UserProfile.normalise(form.getEmail());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        UserProfile user = new UserProfile(form.getName().trim(), email, form.getPhone().trim(),
                encoder.encode(form.getPassword()), Role.CUSTOMER);
        try {
            // Flush now so a second request that slipped past the check above fails here.
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyRegisteredException();
        }
    }
}
