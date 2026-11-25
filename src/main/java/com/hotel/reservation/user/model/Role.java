package com.hotel.reservation.user.model;

/** The four roles from PRD 1.4. Each user has exactly one. */
public enum Role {
    CUSTOMER,
    RECEPTIONIST,
    HOUSEKEEPING,
    ADMIN;

    /** Name used by Spring Security, for example ROLE_ADMIN. */
    public String authority() {
        return "ROLE_" + name();
    }
}
