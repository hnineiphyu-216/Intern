package com.bib.assignment3.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bib.assignment3.service.DepartmentService;
import com.bib.assignment3.service.EmployeeService;

@Controller
@RequestMapping("/admin")
public class AdminController {


    private final EmployeeService employeeService;
    private final DepartmentService departmentService;

    public AdminController(EmployeeService employeeService, DepartmentService departmentService) {
        this.employeeService = employeeService;
        this.departmentService = departmentService;
    }

    @GetMapping("")
    public String AdminDashboard(Model model) {
        model.addAttribute("manager_role", employeeService.findEmployeeWithManagerRole());
        model.addAttribute("member_role", employeeService.findEmployeeWithMemberRole());
        model.addAttribute("user_role", employeeService.findEmployeeWithUserRole());
        model.addAttribute("departments", departmentService.allDepartment());
        return "admin/dashboard";
    }

    @PostMapping("/departments")
    public String createDepartment(@RequestParam String departmentName, RedirectAttributes redirectAttributes) {
        try {
            departmentService.createDepartment(departmentName);
            redirectAttributes.addFlashAttribute("departmentMessage", "Department created successfully.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("departmentError", exception.getMessage());
        }
        return "redirect:/admin";
    }

}
