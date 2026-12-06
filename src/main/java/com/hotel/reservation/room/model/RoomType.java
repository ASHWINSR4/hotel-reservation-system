package com.hotel.reservation.room.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.common.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A kind of room guests can book, with its nightly rate (PRD 2.2). Room types are deactivated,
 * never deleted. The rules here hold whoever calls, so bad values cannot be saved.
 */
@Entity
@Table(name = "room_type")
public class RoomType extends BaseEntity {

    public static final int NAME_LENGTH = 100;
    public static final int DESCRIPTION_LENGTH = 1000;
    public static final int AMENITIES_LENGTH = 255;
    public static final int MAX_GUESTS_LIMIT = 20;
    public static final BigDecimal MAX_RATE = new BigDecimal("99999999.99");

    @Column(nullable = false, unique = true, length = NAME_LENGTH)
    private String name;

    @Column(length = DESCRIPTION_LENGTH)
    private String description;

    @Column(name = "nightly_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal nightlyRate;

    @Column(name = "max_guests", nullable = false)
    private int maxGuests;

    @Column(length = AMENITIES_LENGTH)
    private String amenities;

    @Column(nullable = false)
    private boolean active = true;

    protected RoomType() {
        // for JPA
    }

    public RoomType(String name, String description, BigDecimal nightlyRate, int maxGuests, String amenities) {
        this.name = checkName(name);
        this.description = checkLength(description, DESCRIPTION_LENGTH, "Description");
        this.nightlyRate = checkRate(nightlyRate);
        this.maxGuests = checkMaxGuests(maxGuests);
        this.amenities = checkLength(amenities, AMENITIES_LENGTH, "Amenities");
    }

    /** Changes the details and returns what changed, as short phrases for the audit log (empty if nothing). */
    public List<String> update(String newName, String newDescription, BigDecimal newRate, int newMaxGuests,
            String newAmenities) {
        String checkedName = checkName(newName);
        String checkedDescription = checkLength(newDescription, DESCRIPTION_LENGTH, "Description");
        BigDecimal checkedRate = checkRate(newRate);
        int checkedGuests = checkMaxGuests(newMaxGuests);
        String checkedAmenities = checkLength(newAmenities, AMENITIES_LENGTH, "Amenities");

        List<String> changes = new ArrayList<>();
        if (!name.equals(checkedName)) {
            changes.add("name '" + name + "' -> '" + checkedName + "'");
        }
        if (nightlyRate.compareTo(checkedRate) != 0) {
            changes.add("rate " + nightlyRate + " -> " + checkedRate);
        }
        if (maxGuests != checkedGuests) {
            changes.add("max guests " + maxGuests + " -> " + checkedGuests);
        }
        if (!Objects.equals(description, checkedDescription)) {
            changes.add("description");
        }
        if (!Objects.equals(amenities, checkedAmenities)) {
            changes.add("amenities");
        }
        this.name = checkedName;
        this.description = checkedDescription;
        this.nightlyRate = checkedRate;
        this.maxGuests = checkedGuests;
        this.amenities = checkedAmenities;
        return changes;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public int getMaxGuests() {
        return maxGuests;
    }

    public String getAmenities() {
        return amenities;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    private static String checkName(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessRuleException("Enter a name for the room type.");
        }
        return checkLength(trimmed, NAME_LENGTH, "Name");
    }

    /** Trims, turns blank into null, and refuses text that would not fit the column. */
    private static String checkLength(String value, int max, String label) {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > max) {
            throw new BusinessRuleException(label + " must be at most " + max + " characters.");
        }
        return trimmed;
    }

    private static BigDecimal checkRate(BigDecimal rate) {
        if (rate == null || rate.signum() <= 0) {
            throw new BusinessRuleException("The nightly rate must be more than 0.");
        }
        if (rate.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException("The nightly rate can have at most 2 decimal places.");
        }
        if (rate.compareTo(MAX_RATE) > 0) {
            throw new BusinessRuleException("The nightly rate is too high.");
        }
        return rate.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static int checkMaxGuests(int guests) {
        if (guests < 1 || guests > MAX_GUESTS_LIMIT) {
            throw new BusinessRuleException("Max guests must be between 1 and " + MAX_GUESTS_LIMIT + ".");
        }
        return guests;
    }
}
