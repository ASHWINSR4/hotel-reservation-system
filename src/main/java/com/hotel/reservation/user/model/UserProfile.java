package com.hotel.reservation.user.model;

import java.util.Locale;

import com.hotel.reservation.common.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A person who can sign in. Users are deactivated, never deleted (PRD 2.1),
 * so history stays intact.
 */
@Entity
@Table(name = "user_profile")
public class UserProfile extends BaseEntity {

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String name;

    @NotBlank
    @Email
    @Size(max = 254)
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Size(max = 30)
    @Column(length = 30)
    private String phone;

    /** BCrypt hash. The plain password is never stored. */
    @NotBlank
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    protected UserProfile() {
        // for JPA
    }

    public UserProfile(String name, String email, String phone, String passwordHash, Role role) {
        this.name = name;
        this.email = normalise(email);
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /** Emails are unique regardless of letter case, so they are stored lower case. */
    public static String normalise(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    /** Takes an already hashed password (never the plain text). */
    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }
}
