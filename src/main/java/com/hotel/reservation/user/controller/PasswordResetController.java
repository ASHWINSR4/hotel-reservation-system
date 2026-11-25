package com.hotel.reservation.user.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hotel.reservation.user.dto.ForgotPasswordForm;
import com.hotel.reservation.user.dto.ResetPasswordForm;
import com.hotel.reservation.user.service.InvalidResetTokenException;
import com.hotel.reservation.user.service.PasswordResetService;

import jakarta.validation.Valid;

@Controller
public class PasswordResetController {

    private final PasswordResetService resets;

    public PasswordResetController(PasswordResetService resets) {
        this.resets = resets;
    }

    @GetMapping("/forgot-password")
    public String showForgotForm(@RequestParam(name = "sent", required = false) String sent, Model model) {
        model.addAttribute("form", new ForgotPasswordForm());
        model.addAttribute("sent", sent != null);
        return "forgot-password";
    }

    /** The answer is the same whether or not the email belongs to an account. */
    @PostMapping("/forgot-password")
    public String requestReset(@Valid @ModelAttribute("form") ForgotPasswordForm form, BindingResult result,
            Model model) {
        if (result.hasErrors()) {
            model.addAttribute("sent", false);
            return "forgot-password";
        }
        resets.requestReset(form.getEmail());
        return "redirect:/forgot-password?sent";
    }

    @GetMapping("/reset-password")
    public String showResetForm(@RequestParam(name = "token", required = false) String token, Model model) {
        if (!resets.isTokenValid(token)) {
            return invalid(model);
        }
        ResetPasswordForm form = new ResetPasswordForm();
        form.setToken(token);
        model.addAttribute("form", form);
        model.addAttribute("invalid", false);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String reset(@Valid @ModelAttribute("form") ResetPasswordForm form, BindingResult result, Model model) {
        if (!resets.isTokenValid(form.getToken())) {
            return invalid(model);
        }
        if (form.getPassword() != null && form.getConfirmPassword() != null
                && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "The passwords do not match.");
        }
        if (result.hasErrors()) {
            model.addAttribute("invalid", false);
            return "reset-password";
        }
        try {
            resets.resetPassword(form.getToken(), form.getPassword());
        } catch (InvalidResetTokenException e) {
            return invalid(model);
        }
        return "redirect:/login?reset";
    }

    private String invalid(Model model) {
        model.addAttribute("invalid", true);
        model.addAttribute("form", new ResetPasswordForm());
        return "reset-password";
    }
}
