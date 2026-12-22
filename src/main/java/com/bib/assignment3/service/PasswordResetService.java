package com.bib.assignment3.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.PasswordResetOtp;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.repo.PasswordResetOtpRepository;

@Service
public class PasswordResetService {

    private static final Duration OTP_LIFETIME = Duration.ofMinutes(10);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final EmployeeRepository employeeRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String smtpHost;
    private final String smtpUsername;
    private final String smtpPassword;

    public PasswordResetService(EmployeeRepository employeeRepository,
                                PasswordResetOtpRepository otpRepository,
                                PasswordEncoder passwordEncoder,
                                JavaMailSender mailSender,
                                @Value("${app.mail.from:}") String fromAddress,
                                @Value("${spring.mail.host:}") String smtpHost,
                                @Value("${spring.mail.username:}") String smtpUsername,
                                @Value("${spring.mail.password:}") String smtpPassword) {
        this.employeeRepository = employeeRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
        this.smtpPassword = smtpPassword;
    }

    public Employee adminResetTarget(String adminEmail, Integer employeeId) {
        Employee admin = employeeRepository.findByEmailIgnoreCase(adminEmail)
                .orElseThrow(() -> new IllegalArgumentException("Admin account not found."));
        if (!"admin".equalsIgnoreCase(admin.getRole())) {
            throw new IllegalArgumentException("Only Admin accounts can use this password reset flow.");
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
        if (employee.getId() != admin.getId() && !"member".equalsIgnoreCase(employee.getRole())) {
            throw new IllegalArgumentException("Admins can reset only their own password or a Member password.");
        }
        return employee;
    }

    public void sendAdminResetOtp(String adminEmail, Integer employeeId) {
        if (isBlank(smtpHost) || isBlank(smtpUsername) || isBlank(smtpPassword)) {
            throw new IllegalStateException(
                    "SMTP is not configured. Set MAIL_HOST, MAIL_USERNAME and MAIL_PASSWORD in the workspace .env file, then restart the app.");
        }
        Employee employee = adminResetTarget(adminEmail, employeeId);
        sendOtp(employee);
    }

    public Employee managerResetTarget(String managerEmail, Integer employeeId) {
        Employee manager = employeeRepository.findByEmailIgnoreCase(managerEmail)
                .orElseThrow(() -> new IllegalArgumentException("Manager account not found."));
        if (!"manager".equalsIgnoreCase(manager.getRole())) {
            throw new IllegalArgumentException("Only Managers can use this password reset flow.");
        }

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
        if (employee.getId() != manager.getId()
                && (!"member".equalsIgnoreCase(employee.getRole())
                        || !employeeRepository.existsDepartmentMemberForManager(managerEmail, employeeId))) {
            throw new IllegalArgumentException(
                    "Managers can reset only their own password or a Member password in their departments.");
        }
        return employee;
    }

    public void sendManagerResetOtp(String managerEmail, Integer employeeId) {
        if (isBlank(smtpHost) || isBlank(smtpUsername) || isBlank(smtpPassword)) {
            throw new IllegalStateException(
                    "SMTP is not configured. Set MAIL_HOST, MAIL_USERNAME and MAIL_PASSWORD in the workspace .env file, then restart the app.");
        }
        sendOtp(managerResetTarget(managerEmail, employeeId));
    }

    private void sendOtp(Employee employee) {
        Integer employeeId = employee.getId();
        String otp = String.format(Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1_000_000));

        PasswordResetOtp resetOtp = new PasswordResetOtp();
        resetOtp.setEmployeeId(employeeId);
        resetOtp.setOtpHash(passwordEncoder.encode(otp));
        resetOtp.setExpiresAt(Instant.now().plus(OTP_LIFETIME));
        resetOtp.setFailedAttempts(0);
        otpRepository.save(resetOtp);

        SimpleMailMessage message = new SimpleMailMessage();
        if (fromAddress != null && !fromAddress.isBlank()) {
            message.setFrom(fromAddress);
        }
        message.setTo(employee.getEmail());
        message.setSubject("EmployeeHub password reset verification code");
        message.setText("Your password reset verification code is: " + otp
                + "\n\nThis code expires in 10 minutes. Share it only with the person helping you reset your password. "
                + "If you did not request a password reset, do not share this code.");
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            otpRepository.delete(resetOtp);
            throw exception;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Transactional(noRollbackFor = PasswordResetOtpException.class)
    public void resetPasswordWithOtp(String adminEmail, Integer employeeId, String submittedOtp, String newPassword) {
        verifyAndReset(adminResetTarget(adminEmail, employeeId), employeeId, submittedOtp, newPassword);
    }

    @Transactional(noRollbackFor = PasswordResetOtpException.class)
    public void resetManagerPasswordWithOtp(String managerEmail, Integer employeeId,
                                            String submittedOtp, String newPassword) {
        verifyAndReset(managerResetTarget(managerEmail, employeeId), employeeId, submittedOtp, newPassword);
    }

    private void verifyAndReset(Employee employee, Integer employeeId,
                                String submittedOtp, String newPassword) {
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must contain at least 6 characters.");
        }

        PasswordResetOtp resetOtp = otpRepository.findForUpdate(employeeId)
                .orElseThrow(() -> new PasswordResetOtpException("Request a new OTP before resetting the password."));
        if (!resetOtp.getExpiresAt().isAfter(Instant.now())) {
            otpRepository.delete(resetOtp);
            throw new PasswordResetOtpException("The OTP has expired. Request a new one.");
        }
        if (resetOtp.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            throw new PasswordResetOtpException("Too many incorrect OTP attempts. Request a new OTP.");
        }
        if (submittedOtp == null || !passwordEncoder.matches(submittedOtp, resetOtp.getOtpHash())) {
            resetOtp.setFailedAttempts(resetOtp.getFailedAttempts() + 1);
            otpRepository.save(resetOtp);
            throw new PasswordResetOtpException("The OTP is incorrect.");
        }

        employee.setPassword(passwordEncoder.encode(newPassword));
        employeeRepository.save(employee);
        otpRepository.delete(resetOtp);
    }

}
