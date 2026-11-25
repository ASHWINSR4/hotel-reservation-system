package com.hotel.reservation.notification;

/** Delivers a password reset link to the person who asked for it. */
public interface PasswordResetNotifier {

    void sendResetLink(String email, String resetLink);
}
