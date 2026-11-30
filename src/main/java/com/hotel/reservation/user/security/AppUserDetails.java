package com.hotel.reservation.user.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import com.hotel.reservation.user.model.Role;
import com.hotel.reservation.user.model.UserProfile;

/** The signed-in user as Spring Security sees them. A deactivated user is a disabled account. */
public class AppUserDetails extends User {

    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String displayName;
    private final Role role;

    public AppUserDetails(UserProfile user) {
        super(user.getEmail(), user.getPasswordHash(), user.isActive(), true, true, true,
                List.of(new SimpleGrantedAuthority(user.getRole().authority())));
        this.userId = user.getId();
        this.displayName = user.getName();
        this.role = user.getRole();
    }

    public Long getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Role getRole() {
        return role;
    }
}
