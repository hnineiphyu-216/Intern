package com.bib.assignment3.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.service.EmployeeService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


@Controller
public class SignupController {

    private final EmployeeService employeeService;

    public SignupController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping("/signup")
    public String signup(Model model) {
        model.addAttribute("employee", new Employee());
        return "signup";
    }

    @PostMapping("/signup")
    public String register(@ModelAttribute Employee employee, RedirectAttributes rd) {
        employee.setRole("Member");
        employeeService.addEmployee(employee);
        return "redirect:/login";
    }
    
}
