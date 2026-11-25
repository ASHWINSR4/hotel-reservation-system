package com.hotel.reservation.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Placeholder pages, one per landing spot after sign in. Real pages replace them with each feature. */
@Controller
public class PageController {

    @GetMapping("/")
    public String home() {
        return "home";
    }

    @GetMapping("/staff")
    public String staff() {
        return "staff";
    }

    @GetMapping("/admin")
    public String admin() {
        return "admin";
    }
}
