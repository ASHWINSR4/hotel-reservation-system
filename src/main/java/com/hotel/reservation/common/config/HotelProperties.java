package com.hotel.reservation.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Hotel details from app.hotel.* in application.properties, the single place they are set.
 * Templates read them as ${@hotelProperties.name}. There are no defaults here on purpose,
 * so the values are never written in two places.
 */
@Component
@ConfigurationProperties(prefix = "app.hotel")
@Validated
public class HotelProperties {

    @NotBlank
    private String name;
    private String address;
    private String phone;
    private String email;
    private String timeZone;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    /** The phone number reduced to digits and a leading +, for tel: links. */
    public String getPhoneLink() {
        return phone == null ? "" : phone.replaceAll("[^0-9+]", "");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}
