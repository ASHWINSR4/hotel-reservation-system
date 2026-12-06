package com.hotel.reservation.room.controller;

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
import com.hotel.reservation.room.dto.RoomTypeForm;
import com.hotel.reservation.room.service.DuplicateRoomTypeNameException;
import com.hotel.reservation.room.service.RoomTypeService;

import jakarta.validation.Valid;

/** Admin screens for room types. Only admins reach /admin/** (see SecurityConfig). */
@Controller
@RequestMapping("/admin/room-types")
class RoomTypeController {

    private static final String LIST = "redirect:/admin/room-types";

    private final RoomTypeService types;

    RoomTypeController(RoomTypeService types) {
        this.types = types;
    }

    @GetMapping
    String list(Model model) {
        model.addAttribute("types", types.findAll());
        return "room-types";
    }

    @GetMapping("/new")
    String showCreateForm(Model model) {
        model.addAttribute("form", new RoomTypeForm());
        return formView(model, null);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") RoomTypeForm form, BindingResult result, Model model,
            RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                types.create(form);
                flash.addFlashAttribute("message", "Room type '" + form.getName().trim() + "' was created.");
                return LIST;
            } catch (BusinessRuleException e) {
                reject(result, e);
            }
        }
        return formView(model, null);
    }

    @GetMapping("/{id}/edit")
    String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", RoomTypeForm.from(types.get(id)));
        return formView(model, id);
    }

    @PostMapping("/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute("form") RoomTypeForm form, BindingResult result,
            Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                types.update(id, form);
                flash.addFlashAttribute("message", "Room type '" + form.getName().trim() + "' was saved.");
                return LIST;
            } catch (BusinessRuleException e) {
                reject(result, e);
            }
        }
        return formView(model, id);
    }

    @PostMapping("/{id}/deactivate")
    String deactivate(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room type deactivated.", () -> types.deactivate(id));
    }

    @PostMapping("/{id}/reactivate")
    String reactivate(@PathVariable Long id, RedirectAttributes flash) {
        return act(flash, "Room type reactivated.", () -> types.reactivate(id));
    }

    private static String formView(Model model, Long id) {
        model.addAttribute("typeId", id);
        return "room-type-form";
    }

    /** A name clash belongs to the name field; any other rule is shown at the top of the form. */
    private static void reject(BindingResult result, BusinessRuleException e) {
        if (e instanceof DuplicateRoomTypeNameException) {
            result.rejectValue("name", "taken", e.getMessage());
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
