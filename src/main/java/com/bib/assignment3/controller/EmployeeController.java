package com.bib.assignment3.controller;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.model.Department;
import com.bib.assignment3.model.Employee;
import com.bib.assignment3.service.DepartmentService;
import com.bib.assignment3.service.EmployeeService;
import com.bib.assignment3.service.PasswordResetOtpException;
import com.bib.assignment3.service.PasswordResetService;
import org.springframework.web.bind.annotation.PostMapping;


@RequestMapping("/employee")
@Controller
public class EmployeeController {

    private static final Logger logger = LoggerFactory.getLogger(EmployeeController.class);
    
    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final PasswordResetService passwordResetService;

    public EmployeeController(EmployeeService employeeService,
                              DepartmentService departmentService,
                              PasswordResetService passwordResetService) {
        this.employeeService = employeeService;
        this.departmentService = departmentService;
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("")
    public String EmployeePage(Principal principal, Model model) {
        List<EmployeeViewDto> employees = employeeService.allEmployee();
        model.addAttribute("employees", employees);
        Employee admin = employeeService.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("Admin account not found."));
        model.addAttribute("currentAdminId", admin.getId());
        return "admin/employee/employees";
    }

    @GetMapping("/add")
    public String EmployeeAddingPage(Model model) {
        model.addAttribute("employee", new Employee());
        model.addAttribute("departments", departmentService.allDepartment());
        return "admin/employee/employee-add";
    }

    @PostMapping("/add")
    public String EmployeeAdd(@ModelAttribute("employee") Employee employee,
                              @RequestParam(required = false) List<Integer> departmentIds) {
        employeeService.addEmployee(employee, departmentIds);
        return "redirect:/employee";
    }

    @GetMapping("/{id}/edit")
    public String EmployeeEditPage(@org.springframework.web.bind.annotation.PathVariable Integer id, Model model) {
        Employee employee = employeeService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + id));
        employee.setPassword(null);
        model.addAttribute("employee", employee);
        model.addAttribute("departments", departmentService.allDepartment());
        Set<Integer> selectedDepartmentIds = employee.getDept().stream()
                .map(Department::getId)
                .collect(Collectors.toSet());
        model.addAttribute("selectedDepartmentIds", selectedDepartmentIds);
        return "admin/employee/employee-edit";
    }

    @PostMapping("/{id}/edit")
    public String EmployeeUpdate(@org.springframework.web.bind.annotation.PathVariable Integer id,
                                 @ModelAttribute("employee") Employee employee,
                                 @RequestParam(required = false) List<Integer> departmentIds) {
        employee.setId(id);
        employeeService.updateEmployee(employee, departmentIds);
        return "redirect:/employee";
    }

    @GetMapping("/{id}/reset-password")
    public String resetPasswordPage(@org.springframework.web.bind.annotation.PathVariable Integer id, Model model,
                                    Principal principal, RedirectAttributes redirectAttributes) {
        Employee employee;
        try {
            employee = passwordResetService.adminResetTarget(principal.getName(), id);
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/employee";
        }
        model.addAttribute("employee", employee);
        model.addAttribute("sendOtpAction", "/employee/" + id + "/reset-password/send-otp");
        model.addAttribute("cancelAction", "/employee");
        return "admin/employee/request-reset-otp";
    }

    @PostMapping("/{id}/reset-password/send-otp")
    public String sendResetOtp(@org.springframework.web.bind.annotation.PathVariable Integer id,
                               Principal principal,
                               RedirectAttributes redirectAttributes) {
        try {
            passwordResetService.sendAdminResetOtp(principal.getName(), id);
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/employee";
        } catch (IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/employee";
        } catch (MailException exception) {
            logger.error("Could not send password reset OTP email for employee id {}", id, exception);
            redirectAttributes.addFlashAttribute("passwordError",
                    "Could not send OTP email. Check the server log and verify MAIL_HOST=smtp.gmail.com, "
                            + "MAIL_USERNAME, and a valid Google App Password in .env. Restart the app after changes.");
            return "redirect:/employee";
        }
        redirectAttributes.addFlashAttribute("passwordMessage",
                "OTP sent to the user's email. Ask the user to share the code with you.");
        return "redirect:/employee/" + id + "/reset-password/verify";
    }

    @GetMapping("/{id}/reset-password/verify")
    public String verifyResetOtpPage(@org.springframework.web.bind.annotation.PathVariable Integer id, Model model,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes) {
        Employee employee;
        try {
            employee = passwordResetService.adminResetTarget(principal.getName(), id);
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/employee";
        }
        model.addAttribute("employee", employee);
        model.addAttribute("verifyOtpAction", "/employee/" + id + "/reset-password/verify");
        model.addAttribute("cancelAction", "/employee");
        return "admin/employee/verify-reset-otp";
    }

    @PostMapping("/{id}/reset-password/verify")
    public String verifyResetOtp(@org.springframework.web.bind.annotation.PathVariable Integer id,
                                 Principal principal,
                                 @RequestParam String otp,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes redirectAttributes) {
        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("passwordError", "The passwords do not match.");
            return "redirect:/employee/" + id + "/reset-password/verify";
        }
        try {
            passwordResetService.resetPasswordWithOtp(principal.getName(), id, otp, newPassword);
        } catch (IllegalArgumentException | PasswordResetOtpException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/employee/" + id + "/reset-password/verify";
        }
        redirectAttributes.addFlashAttribute("passwordMessage", "Password reset successfully.");
        return "redirect:/employee";
    }

    @PostMapping("/{id}/delete")
    public String EmployeeDelete(@org.springframework.web.bind.annotation.PathVariable Integer id) {
        employeeService.dropEmployee(id);
        return "redirect:/employee";
    }
    
}
