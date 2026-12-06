package com.hotel.reservation.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the register page submits. It has no role field, so a request cannot choose its own role. */
public class RegisterForm {

    @NotBlank(message = "Enter your name.")
    @Size(max = 100, message = "Use 100 characters or fewer.")
    private String name;

    @NotBlank(message = "Enter your email address.")
    @Email(message = "Enter a valid email address, like name@example.com.")
    @Pattern(regexp = ".+@.+\\..+", message = "Enter a valid email address, like name@example.com.")
    @Size(max = 254, message = "Use 254 characters or fewer.")
    private String email;

    @NotBlank(message = "Enter your phone number.")
    @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$",
            message = "Enter a phone number with 7 to 20 digits. You can use +, spaces, brackets and dashes.")
    private String phone;

    @NotBlank(message = "Choose a password.")
    @StrongPassword
    private String password;

    @NotBlank(message = "Enter the password again.")
    private String confirmPassword;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = trim(name);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = trim(email);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = trim(phone);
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

    /** People often paste a stray space. Passwords are never trimmed. */
    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
