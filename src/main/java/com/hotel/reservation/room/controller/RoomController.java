package com.hotel.reservation.room.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.hotel.reservation.common.exception.BusinessRuleException;
import com.hotel.reservation.room.dto.RoomForm;
import com.hotel.reservation.room.model.Room;
import com.hotel.reservation.room.model.RoomType;
import com.hotel.reservation.room.service.DuplicateRoomNumberException;
import com.hotel.reservation.room.service.InactiveRoomTypeException;
import com.hotel.reservation.room.service.RoomService;
import com.hotel.reservation.room.service.RoomTypeService;

import jakarta.validation.Valid;

/** Admin screens for rooms. Only admins reach /admin/** (see SecurityConfig). */
@Controller
@RequestMapping("/admin/rooms")
class RoomController {

    private static final String LIST = "redirect:/admin/rooms";

    private final RoomService rooms;
    private final RoomTypeService types;

    RoomController(RoomService rooms, RoomTypeService types) {
        this.rooms = rooms;
        this.types = types;
    }

    @GetMapping
    String list(Model model) {
        model.addAttribute("rooms", rooms.findAll());
        return "rooms";
    }

    @GetMapping("/new")
    String showCreateForm(Model model) {
        model.addAttribute("form", new RoomForm());
        return formView(model, null, null);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") RoomForm form, BindingResult result, Model model,
            RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Room room = rooms.create(form);
                flash.addFlashAttribute("message", "Room " + room.getRoomNumber() + " was created.");
                return LIST;
            } catch (BusinessRuleException e) {
                reject(result, e);
            }
        }
        return formView(model, null, null);
    }

    @GetMapping("/{id}/edit")
    String showEditForm(@PathVariable Long id, Model model) {
        Room room = rooms.get(id);
        model.addAttribute("form", RoomForm.from(room));
        return formView(model, id, room.getRoomType());
    }

    @PostMapping("/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute("form") RoomForm form, BindingResult result,
            Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Room room = rooms.update(id, form);
                flash.addFlashAttribute("message", "Room " + room.getRoomNumber() + " was saved.");
                return LIST;
            } catch (BusinessRuleException e) {
                reject(result, e);
            }
        }
        return formView(model, id, rooms.get(id).getRoomType());
    }

    @PostMapping("/{id}/deactivate")
    String deactivate(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room deactivated.", () -> rooms.deactivate(id));
    }

    @PostMapping("/{id}/reactivate")
    String reactivate(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room reactivated.", () -> rooms.reactivate(id));
    }

    @PostMapping("/{id}/out-of-service")
    String markOutOfService(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room marked out of service.", () -> rooms.markOutOfService(id));
    }

    @PostMapping("/{id}/available")
    String markAvailable(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room marked available.", () -> rooms.markAvailable(id));
    }

    /** The choices are the active room types, plus the room's current type if it has since been deactivated. */
    private String formView(Model model, Long id, RoomType current) {
        List<RoomType> choices = new ArrayList<>(types.findActive());
        if (current != null && choices.stream().noneMatch(t -> t.getId().equals(current.getId()))) {
            choices.add(current);
        }
        model.addAttribute("types", choices);
        model.addAttribute("roomId", id);
        return "room-form";
    }

    private static void reject(BindingResult result, BusinessRuleException e) {
        if (e instanceof DuplicateRoomNumberException) {
            result.rejectValue("roomNumber", "taken", e.getMessage());
        } else if (e instanceof InactiveRoomTypeException) {
            result.rejectValue("roomTypeId", "inactive", e.getMessage());
        } else {
            result.reject("rule", e.getMessage());
        }
    }

    private static String act(RedirectAttributes flash, String done, Runnable action) {
        try {
            action.run();
            flash.addFlashAttribute("message", done);
        } catch (BusinessRuleException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return LIST;
    }
}
