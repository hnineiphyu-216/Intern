package com.bib.assignment3.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.PasswordResetOtp;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.repo.PasswordResetOtpRepository;

class PasswordResetServiceTest {

    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final PasswordResetOtpRepository otpRepository = mock(PasswordResetOtpRepository.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final PasswordResetService passwordResetService =
            new PasswordResetService(employeeRepository, otpRepository, passwordEncoder, mailSender,
                    "noreply@example.test", "smtp.example.test", "sender@example.test", "test-password");

    @Test
    void sendsOtpAndResetsPasswordAfterCodeVerification() {
        Employee admin = new Employee();
        admin.setId(20);
        admin.setEmail("admin@example.test");
        admin.setRole("Admin");
        Employee employee = new Employee();
        employee.setId(21);
        employee.setEmail("member@gmail.com");
        employee.setRole("Member");
        when(employeeRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(admin));
        when(employeeRepository.findById(21)).thenReturn(Optional.of(employee));

        passwordResetService.sendAdminResetOtp("admin@example.test", 21);

        org.mockito.ArgumentCaptor<SimpleMailMessage> mailCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        SimpleMailMessage sentMail = mailCaptor.getValue();
        assertEquals("member@gmail.com", sentMail.getTo()[0]);
        assertEquals("noreply@example.test", sentMail.getFrom());
        assertTrue(sentMail.getText().contains("expires in 10 minutes"));
        Matcher codeMatcher = Pattern.compile("code is: (\\d{6})").matcher(sentMail.getText());
        assertTrue(codeMatcher.find());
        String otp = codeMatcher.group(1);

        org.mockito.ArgumentCaptor<PasswordResetOtp> otpCaptor =
                org.mockito.ArgumentCaptor.forClass(PasswordResetOtp.class);
        verify(otpRepository).save(otpCaptor.capture());
        PasswordResetOtp savedOtp = otpCaptor.getValue();
        assertTrue(passwordEncoder.matches(otp, savedOtp.getOtpHash()));
        assertFalse(savedOtp.getOtpHash().contains(otp));
        when(otpRepository.findForUpdate(21)).thenReturn(Optional.of(savedOtp));

        passwordResetService.resetPasswordWithOtp(
                "admin@example.test", 21, otp, "replacement-password");

        assertTrue(passwordEncoder.matches("replacement-password", employee.getPassword()));
        when(employeeRepository.findByEmailIgnoreCase("member@gmail.com")).thenReturn(Optional.of(employee));
        UserDetails loginUser = new EmployeeDetailsService(employeeRepository)
                .loadUserByUsername("member@gmail.com");
        assertTrue(passwordEncoder.matches("replacement-password", loginUser.getPassword()));
        verify(employeeRepository).save(employee);
        verify(otpRepository).delete(savedOtp);
    }

    @Test
    void doesNotEmailOtpForManagerAccounts() {
        Employee admin = new Employee();
        admin.setId(20);
        admin.setEmail("admin@example.test");
        admin.setRole("Admin");
        Employee manager = new Employee();
        manager.setId(22);
        manager.setRole("Manager");
        when(employeeRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(admin));
        when(employeeRepository.findById(22)).thenReturn(Optional.of(manager));

        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.sendAdminResetOtp("admin@example.test", 22));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(otpRepository, never()).save(any(PasswordResetOtp.class));
    }

    @Test
    void reportsMissingSmtpConfiguration() {
        PasswordResetService unconfiguredService =
                new PasswordResetService(employeeRepository, otpRepository, passwordEncoder, mailSender,
                        "", "", "", "");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> unconfiguredService.sendAdminResetOtp("admin@example.test", 24));

        assertTrue(exception.getMessage().contains("MAIL_HOST"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void incorrectOtpConsumesAnAttempt() {
        PasswordResetOtp savedOtp = new PasswordResetOtp();
        savedOtp.setEmployeeId(23);
        savedOtp.setOtpHash(passwordEncoder.encode("123456"));
        savedOtp.setExpiresAt(java.time.Instant.now().plusSeconds(600));
        Employee admin = new Employee();
        admin.setId(20);
        admin.setEmail("admin@example.test");
        admin.setRole("Admin");
        Employee member = new Employee();
        member.setId(23);
        member.setRole("Member");
        when(employeeRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(admin));
        when(employeeRepository.findById(23)).thenReturn(Optional.of(member));
        when(otpRepository.findForUpdate(23)).thenReturn(Optional.of(savedOtp));

        assertThrows(PasswordResetOtpException.class,
                () -> passwordResetService.resetPasswordWithOtp(
                        "admin@example.test", 23, "000000", "replacement-password"));

        assertEquals(1, savedOtp.getFailedAttempts());
        verify(otpRepository).save(savedOtp);
    }

    @Test
    void adminCanResetOwnPasswordButNotAnotherAdmin() {
        Employee admin = new Employee();
        admin.setId(25);
        admin.setEmail("admin@example.test");
        admin.setRole("Admin");
        Employee otherAdmin = new Employee();
        otherAdmin.setId(26);
        otherAdmin.setRole("Admin");
        Employee manager = new Employee();
        manager.setId(27);
        manager.setRole("Manager");
        Employee user = new Employee();
        user.setId(28);
        user.setRole("User");
        when(employeeRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(admin));
        when(employeeRepository.findById(25)).thenReturn(Optional.of(admin));
        when(employeeRepository.findById(26)).thenReturn(Optional.of(otherAdmin));
        when(employeeRepository.findById(27)).thenReturn(Optional.of(manager));
        when(employeeRepository.findById(28)).thenReturn(Optional.of(user));

        assertTrue(passwordResetService.adminResetTarget("admin@example.test", 25) == admin);
        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.adminResetTarget("admin@example.test", 26));
        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.adminResetTarget("admin@example.test", 27));
        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.adminResetTarget("admin@example.test", 28));
    }

    @Test
    void managerCanEmailOtpToDepartmentMemberAndResetAfterVerification() {
        Employee manager = new Employee();
        manager.setId(30);
        manager.setEmail("manager@gmail.com");
        manager.setRole("Manager");
        Employee member = new Employee();
        member.setId(31);
        member.setEmail("member@gmail.com");
        member.setRole("Member");
        when(employeeRepository.findByEmailIgnoreCase("manager@gmail.com")).thenReturn(Optional.of(manager));
        when(employeeRepository.findById(31)).thenReturn(Optional.of(member));
        when(employeeRepository.existsDepartmentMemberForManager("manager@gmail.com", 31)).thenReturn(true);

        passwordResetService.sendManagerResetOtp("manager@gmail.com", 31);

        org.mockito.ArgumentCaptor<SimpleMailMessage> mailCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals("member@gmail.com", mailCaptor.getValue().getTo()[0]);
        Matcher codeMatcher = Pattern.compile("code is: (\\d{6})").matcher(mailCaptor.getValue().getText());
        assertTrue(codeMatcher.find());
        String otp = codeMatcher.group(1);

        org.mockito.ArgumentCaptor<PasswordResetOtp> otpCaptor =
                org.mockito.ArgumentCaptor.forClass(PasswordResetOtp.class);
        verify(otpRepository).save(otpCaptor.capture());
        when(otpRepository.findForUpdate(31)).thenReturn(Optional.of(otpCaptor.getValue()));

        passwordResetService.resetManagerPasswordWithOtp(
                "manager@gmail.com", 31, otp, "replacement-password");

        assertTrue(passwordEncoder.matches("replacement-password", member.getPassword()));
        verify(employeeRepository).save(member);
        verify(otpRepository).delete(otpCaptor.getValue());
    }

    @Test
    void managerCanEmailOtpToAndResetOwnAccount() {
        Employee manager = new Employee();
        manager.setId(32);
        manager.setEmail("manager@gmail.com");
        manager.setRole("Manager");
        when(employeeRepository.findByEmailIgnoreCase("manager@gmail.com")).thenReturn(Optional.of(manager));
        when(employeeRepository.findById(32)).thenReturn(Optional.of(manager));

        passwordResetService.sendManagerResetOtp("manager@gmail.com", 32);

        org.mockito.ArgumentCaptor<SimpleMailMessage> mailCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals("manager@gmail.com", mailCaptor.getValue().getTo()[0]);
        Matcher codeMatcher = Pattern.compile("code is: (\\d{6})").matcher(mailCaptor.getValue().getText());
        assertTrue(codeMatcher.find());
        String otp = codeMatcher.group(1);

        org.mockito.ArgumentCaptor<PasswordResetOtp> otpCaptor =
                org.mockito.ArgumentCaptor.forClass(PasswordResetOtp.class);
        verify(otpRepository).save(otpCaptor.capture());
        when(otpRepository.findForUpdate(32)).thenReturn(Optional.of(otpCaptor.getValue()));

        passwordResetService.resetManagerPasswordWithOtp(
                "manager@gmail.com", 32, otp, "replacement-password");

        assertTrue(passwordEncoder.matches("replacement-password", manager.getPassword()));
        verify(employeeRepository).save(manager);
    }
}
