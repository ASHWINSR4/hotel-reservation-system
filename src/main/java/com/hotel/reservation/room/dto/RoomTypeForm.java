package com.hotel.reservation.room.dto;

import java.math.BigDecimal;

import com.hotel.reservation.room.model.RoomType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The room type form. The messages are shown next to the fields. */
public class RoomTypeForm {

    @NotBlank(message = "Enter a name for the room type.")
    @Size(max = RoomType.NAME_LENGTH, message = "The name can be at most 100 characters.")
    private String name;

    @Size(max = RoomType.DESCRIPTION_LENGTH, message = "The description can be at most 1000 characters.")
    private String description;

    @NotNull(message = "Enter the nightly rate.")
    @DecimalMin(value = "0.01", message = "The nightly rate must be more than 0.")
    @Digits(integer = 8, fraction = 2, message = "Use at most 8 digits and 2 decimals, for example 120.00.")
    private BigDecimal nightlyRate;

    @NotNull(message = "Enter how many guests the room sleeps.")
    @Min(value = 1, message = "A room must sleep at least 1 guest.")
    @Max(value = RoomType.MAX_GUESTS_LIMIT, message = "Max guests can be at most 20.")
    private Integer maxGuests;

    @Size(max = RoomType.AMENITIES_LENGTH, message = "Amenities can be at most 255 characters.")
    private String amenities;

    public static RoomTypeForm from(RoomType type) {
        RoomTypeForm form = new RoomTypeForm();
        form.name = type.getName();
        form.description = type.getDescription();
        form.nightlyRate = type.getNightlyRate();
        form.maxGuests = type.getMaxGuests();
        form.amenities = type.getAmenities();
        return form;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public void setNightlyRate(BigDecimal nightlyRate) {
        this.nightlyRate = nightlyRate;
    }

    public Integer getMaxGuests() {
        return maxGuests;
    }

    public void setMaxGuests(Integer maxGuests) {
        this.maxGuests = maxGuests;
    }

    public String getAmenities() {
        return amenities;
    }

    public void setAmenities(String amenities) {
        this.amenities = amenities;
    }
}
