package com.hotel.reservation.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Hotel details from app.hotel.* in application.properties. Templates read them as ${@hotelProperties.name}. */
@Component
@ConfigurationProperties(prefix = "app.hotel")
public class HotelProperties {

    private String name = "Hotel Name";
    private String address = "";
    private String phone = "";
    private String email = "";
    private String timeZone = "UTC";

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
