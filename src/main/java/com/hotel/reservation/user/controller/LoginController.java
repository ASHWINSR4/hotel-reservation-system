package com.hotel.reservation.user.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hotel.reservation.user.security.RoleRedirect;

@Controller
public class LoginController {

    @GetMapping("/login")
    public String login(Authentication authentication, @RequestParam(name = "error", required = false) String error,
            Model model) {
        // Someone who is already signed in goes straight to their own page.
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:" + RoleRedirect.pathFor(authentication.getAuthorities());
        }
        model.addAttribute("failed", error != null);
        return "login";
    }
}
