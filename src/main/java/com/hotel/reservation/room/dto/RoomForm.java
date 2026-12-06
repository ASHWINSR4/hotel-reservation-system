package com.hotel.reservation.room.dto;

import com.hotel.reservation.room.model.Room;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** The room form. Status is not part of it: rooms are marked out of service from the list. */
public class RoomForm {

    @NotBlank(message = "Enter the room number.")
    @Pattern(regexp = "^\\s*[A-Za-z0-9-]{1,10}\\s*$", message = "Use 1 to 10 letters, numbers or dashes.")
    private String roomNumber;

    @NotNull(message = "Enter the floor.")
    @Min(value = Room.MIN_FLOOR, message = "The floor must be between -5 and 100.")
    @Max(value = Room.MAX_FLOOR, message = "The floor must be between -5 and 100.")
    private Integer floor;

    @NotNull(message = "Choose a room type.")
    private Long roomTypeId;

    public static RoomForm from(Room room) {
        RoomForm form = new RoomForm();
        form.roomNumber = room.getRoomNumber();
        form.floor = room.getFloor();
        form.roomTypeId = room.getRoomType().getId();
        return form;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public Integer getFloor() {
        return floor;
    }

    public void setFloor(Integer floor) {
        this.floor = floor;
    }

    public Long getRoomTypeId() {
        return roomTypeId;
    }

    public void setRoomTypeId(Long roomTypeId) {
        this.roomTypeId = roomTypeId;
    }
}
