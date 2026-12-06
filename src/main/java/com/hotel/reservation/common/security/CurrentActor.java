package com.hotel.reservation.common.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hotel.reservation.user.security.AppUserDetails;

/** Who is making the current request, for audit entries. Both fields are null when nobody is signed in. */
public record CurrentActor(Long userId, String email) {

    public static CurrentActor current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return new CurrentActor(null, null);
        }
        if (auth.getPrincipal() instanceof AppUserDetails user) {
            return new CurrentActor(user.getUserId(), user.getUsername());
        }
        return new CurrentActor(null, auth.getName());
    }
}
