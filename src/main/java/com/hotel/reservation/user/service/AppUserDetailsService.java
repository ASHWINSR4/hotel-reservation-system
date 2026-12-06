package com.hotel.reservation.user.service;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;
import com.hotel.reservation.user.security.AppUserDetails;

/** Loads users by email for sign in. Deactivated users load as disabled, so they cannot sign in. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return users.findByEmail(UserProfile.normalise(email))
                .map(AppUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
    }
}
