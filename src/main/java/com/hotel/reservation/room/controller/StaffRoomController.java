package com.hotel.reservation.room.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.hotel.reservation.room.service.RoomService;
import com.hotel.reservation.room.service.RoomTypeService;

/** Read-only room lists for the front desk. Receptionists and admins reach /staff/** (see SecurityConfig). */
@Controller
class StaffRoomController {

    private final RoomService rooms;
    private final RoomTypeService types;

    StaffRoomController(RoomService rooms, RoomTypeService types) {
        this.rooms = rooms;
        this.types = types;
    }

    @GetMapping("/staff/rooms")
    String rooms(Model model) {
        model.addAttribute("rooms", rooms.findAll());
        model.addAttribute("types", types.findAll());
        return "staff-rooms";
    }
}
