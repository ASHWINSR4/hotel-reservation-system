package com.hotel.reservation.user.security;

import java.util.Collection;

import org.springframework.security.core.GrantedAuthority;

import com.hotel.reservation.user.model.Role;

/** Where each role lands after signing in. */
public final class RoleRedirect {

    private RoleRedirect() {
    }

    public static String pathFor(Collection<? extends GrantedAuthority> authorities) {
        if (has(authorities, Role.ADMIN)) {
            return "/admin";
        }
        if (has(authorities, Role.RECEPTIONIST)) {
            return "/staff";
        }
        // Customers, and housekeeping until its V2 pages exist.
        return "/";
    }

    private static boolean has(Collection<? extends GrantedAuthority> authorities, Role role) {
        return authorities.stream().anyMatch(a -> a.getAuthority().equals(role.authority()));
    }
}
