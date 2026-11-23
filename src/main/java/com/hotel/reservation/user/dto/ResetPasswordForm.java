package com.hotel.reservation.user.dto;

import jakarta.validation.constraints.NotBlank;

public class ResetPasswordForm {

    private String token;

    @NotBlank(message = "Choose a new password.")
    @StrongPassword
    private String password;

    @NotBlank(message = "Enter the new password again.")
    private String confirmPassword;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }
}
