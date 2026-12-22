package com.bib.assignment3.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/access-denied")
    public String accessDenied(@RequestParam(required = false) String reason, Model model) {
        model.addAttribute("passwordResetDenied", "password-reset".equals(reason));
        return "access-denied";
    }
}
