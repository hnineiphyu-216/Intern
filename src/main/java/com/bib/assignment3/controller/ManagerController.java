package com.bib.assignment3.controller;

import java.security.Principal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.service.DepartmentService;
import com.bib.assignment3.service.EmployeeService;
import com.bib.assignment3.service.PasswordResetOtpException;
import com.bib.assignment3.service.PasswordResetService;

@Controller
@RequestMapping("/manager")
public class ManagerController {

    private static final Logger logger = LoggerFactory.getLogger(ManagerController.class);
    
    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final PasswordResetService passwordResetService;
    

    public ManagerController(EmployeeService employeeService,
                             DepartmentService departmentService,
                             PasswordResetService passwordResetService) {
        this.employeeService = employeeService;
        this.departmentService = departmentService;
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("")
    public String DepartmentPage(Principal principal, Model model) {
        model.addAttribute("departments", departmentService.departmentsForManager(principal.getName()));
        model.addAttribute("employeeWithDept", employeeService.departmentMembersForManager(principal.getName()));
        Employee manager = employeeService.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("Manager account not found."));
        model.addAttribute("managerId", manager.getId());
        return "manager/dashboard";
    }

    @GetMapping("/employees/{id}/reset-password")
    public String resetPasswordPage(@PathVariable Integer id, Principal principal, Model model,
                                    RedirectAttributes redirectAttributes) {
        Employee employee;
        try {
            employee = passwordResetService.managerResetTarget(principal.getName(), id);
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("passwordError",
                    exception.getMessage());
            return "redirect:/manager";
        }

        model.addAttribute("employee", employee);
        model.addAttribute("sendOtpAction", "/manager/employees/" + id + "/reset-password/send-otp");
        model.addAttribute("cancelAction", "/manager");
        return "admin/employee/request-reset-otp";
    }

    @PostMapping("/employees/{id}/reset-password/send-otp")
    public String sendResetOtp(@PathVariable Integer id, Principal principal,
                               RedirectAttributes redirectAttributes) {
        try {
            passwordResetService.sendManagerResetOtp(principal.getName(), id);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/manager";
        } catch (MailException exception) {
            logger.error("Could not send manager password reset OTP for employee id {}", id, exception);
            redirectAttributes.addFlashAttribute("passwordError",
                    "Could not send OTP email. Check SMTP settings and the server log.");
            return "redirect:/manager";
        }
        redirectAttributes.addFlashAttribute("passwordMessage",
                "OTP sent to the account's registered email. Enter it to continue.");
        return "redirect:/manager/employees/" + id + "/reset-password/verify";
    }

    @GetMapping("/employees/{id}/reset-password/verify")
    public String verifyResetOtpPage(@PathVariable Integer id, Principal principal, Model model,
                                     RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("employee", passwordResetService.managerResetTarget(principal.getName(), id));
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/manager";
        }
        model.addAttribute("verifyOtpAction", "/manager/employees/" + id + "/reset-password/verify");
        model.addAttribute("cancelAction", "/manager");
        return "admin/employee/verify-reset-otp";
    }

    @PostMapping("/employees/{id}/reset-password/verify")
    public String verifyResetOtp(@PathVariable Integer id, Principal principal,
                                 @RequestParam String otp,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes redirectAttributes) {
        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("passwordError", "The passwords do not match.");
            return "redirect:/manager/employees/" + id + "/reset-password/verify";
        }
        try {
            passwordResetService.resetManagerPasswordWithOtp(principal.getName(), id, otp, newPassword);
        } catch (IllegalArgumentException | PasswordResetOtpException exception) {
            redirectAttributes.addFlashAttribute("passwordError", exception.getMessage());
            return "redirect:/manager/employees/" + id + "/reset-password/verify";
        }
        redirectAttributes.addFlashAttribute("passwordMessage", "Password reset successfully.");
        return "redirect:/manager";
    }
}
