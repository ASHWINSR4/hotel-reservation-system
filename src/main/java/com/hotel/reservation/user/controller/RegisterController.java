package com.hotel.reservation.user.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.hotel.reservation.user.dto.RegisterForm;
import com.hotel.reservation.user.security.RoleRedirect;
import com.hotel.reservation.user.service.EmailAlreadyRegisteredException;
import com.hotel.reservation.user.service.UserService;

import jakarta.validation.Valid;

@Controller
public class RegisterController {

    private final UserService userService;

    public RegisterController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/register")
    public String showForm(Authentication authentication, Model model) {
        if (isSignedIn(authentication)) {
            return "redirect:" + RoleRedirect.pathFor(authentication.getAuthorities());
        }
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult result) {
        if (form.getPassword() != null && form.getConfirmPassword() != null
                && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "The passwords do not match.");
        }
        if (result.hasErrors()) {
            return "register";
        }
        try {
            userService.register(form);
        } catch (EmailAlreadyRegisteredException e) {
            result.rejectValue("email", "taken", "That email is already registered. Try signing in instead.");
            return "register";
        }
        return "redirect:/login?registered";
    }

    static boolean isSignedIn(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }
}
