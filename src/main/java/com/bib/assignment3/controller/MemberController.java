package com.bib.assignment3.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.bib.assignment3.service.EmployeeService;

@Controller
@RequestMapping("/member")
public class MemberController {

    private final EmployeeService employeeService;

    public MemberController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping("")
    public String dashboard(Principal principal, Model model) {
        model.addAttribute("member", employeeService.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("Member account not found.")));
        return "member/dashboard";
    }
}
